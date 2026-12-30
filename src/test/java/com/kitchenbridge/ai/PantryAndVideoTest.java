package com.kitchenbridge.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kitchenbridge.common.Messages;
import com.kitchenbridge.recipe.RecipeModels.IngredientInput;
import com.kitchenbridge.recipe.SourceType;
import com.sun.net.httpserver.HttpServer;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PantryAndVideoTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final Messages messages = mock(Messages.class);
    private final OpenAiClient ai = mock(OpenAiClient.class);
    private final PantrySuggestions pantry = new PantrySuggestions(mapper, ai, messages);
    private final PantryStore.Stock same = new PantryStore.Stock(8, "  ＣＲＥＡＭ ", null, "");
    private final PantryStore.Stock stock = new PantryStore.Stock(57, "우유", new BigDecimal("250"), "ml");
    private PantrySuggestions.Dish dish(BigDecimal amount) {
        return new PantrySuggestions.Dish("파스타", List.of(new IngredientInput("cream",amount,"ml","")),List.of("섞기"),0);
    }

    @Test void noChargeForBadIndex() {
        var invalid = new PantrySuggestions.Dish("파스타",dish(null).ingredients(),List.of(),3);
        assertThatThrownBy(() -> pantry.suggest(invalid, List.of(stock))).hasMessage("error.ingredientIndex");
        verifyNoInteractions(ai);
    }
    @Test void discardOutOfRangeDuplicateAndFabricatedCandidates() throws Exception {
        when(ai.structured(eq("pantry_choices"), anyString(), anyString(), anyString())).thenReturn(mapper.readTree("""
           {"choices":[
             {"index":null,"name":"두유","quantity":200,"unit":"ml","reason":"extra","caution":"ignored"},
             {"index":-1,"reason":"bad","caution":"bad"},
             {"index":1,"reason":"not here","caution":"bad"},
             {"index":0,"name":"not in the fridge","quantity":180,"unit":"ml","reason":"대체 가능","caution":"농도 조절"},
             {"index":0,"quantity":90,"unit":"g","reason":"duplicate","caution":"ignored"}]}
           """));
        var choices = pantry.suggest(dish(new BigDecimal("150")), List.of(same,stock));
        assertThat(choices).containsExactly(new PantrySuggestions.Choice(57L,"우유",new BigDecimal("180"),"ml","대체 가능","농도 조절"));
        assertThat(pantry.suggest(dish(null),List.of(stock)).getFirst().quantity()).isNull();
    }
    @Test void emptyPantryCanStillUseGeneralSuggestionsForOneCall() throws Exception {
        when(ai.structured(eq("pantry_choices"),anyString(),anyString(),anyString())).thenReturn(mapper.readTree("""
            {"choices":[{"index":null,"name":"cream","reason":"same","caution":"discard"},
                        {"index":42,"name":"invalid","reason":"bad index","caution":"discard"},
                        {"index":null,"name":"두유","quantity":180,"unit":"ml","reason":"질감","caution":"단맛 확인"},
                        {"index":null,"name":" 두유 ","quantity":20,"unit":"ml","reason":"duplicate","caution":"discard"}]}
            """));
        assertThat(pantry.suggest(dish(new BigDecimal("150")),List.of())).containsExactly(
                new PantrySuggestions.Choice(null,"두유",new BigDecimal("180"),"ml","질감","단맛 확인"));
        verify(ai,times(1)).structured(anyString(),anyString(),anyString(),contains("\"candidates\":[]"));
    }
    @Test void irrelevantPantryOffersOnlyOutsideSuggestions() throws Exception {
        when(ai.structured(anyString(),anyString(),anyString(),anyString())).thenReturn(mapper.readTree("""
            {"choices":[{"index":null,"name":"우유","reason":"already in stock","caution":"ignored"},
                        {"index":null,"name":"두유","quantity":-42,"unit":"ml","reason":"질감","caution":"단맛 확인"}]}
            """));
        assertThat(pantry.suggest(dish(BigDecimal.ONE),List.of(same,stock))).containsExactly(
                new PantrySuggestions.Choice(null,"두유",null,"ml","질감","단맛 확인"));
    }
    private JsonNode video(String privacy, String duration) {
        return mapper.valueToTree(Map.of("status",Map.of("privacyStatus",privacy),"contentDetails",Map.of("duration",duration)));
    }
    @Test void publicOnlyUpToFifteenMinutes() {
        YouTubeClient.checkPublic(video("public","PT15M"));
        for(String length: List.of("PT0S","PT15M1S","PT3H","unknown"))
            assertThatThrownBy(() -> YouTubeClient.checkPublic(video("public",length))).hasMessage("error.videoLength");
        for(String access: List.of("unlisted","private"))
            assertThatThrownBy(() -> YouTubeClient.checkPublic(video(access,"PT2M"))).hasMessage("error.youtubeNotFound");
    }

    @Test void videoRequestUsesCanonicalUrlAndOneAttemptAndReturnsReviewableData() throws Exception {
        var budget = mock(AiCallBudget.class);
        var videos = mock(YouTubeClient.class);
        String url = "https://youtu.be/abcdefghijk?si=tracking";
        String clean = "https://www.youtube.com/watch?v=abcdefghijk";
        when(videos.configured()).thenReturn(true);
        when(videos.checkedPublicUrl(url)).thenReturn(clean);
        when(budget.remaining()).thenReturn(2,0);
        when(messages.languageName()).thenReturn("Korean");
        var body = new AtomicReference<JsonNode>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/generate", exchange -> {
            try(exchange) {
                body.set(mapper.readTree(exchange.getRequestBody()));
                String recipe = """
                  {"servings":2,"ingredients":[{"name":"우유","quantity":null,"unit":"ml","note":"조금"}],"steps":["[01:12] 우유를 붓는다."]}
                  """;
                var res = mapper.writeValueAsBytes(Map.of("candidates",List.of(Map.of(
                        "finishReason","STOP","content",Map.of("parts",List.of(Map.of("text",recipe)))))));
                exchange.sendResponseHeaders(200,res.length);
                exchange.getResponseBody().write(res);
            }
        });
        server.start();
        try(var factory = Validation.buildDefaultValidatorFactory()) {
            var client = new GeminiVideoClient("local-test",videos,mapper,messages,factory.getValidator(),budget,
                    URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"));
            var preview = client.extract(url);
            assertThat(body.get().at("/contents/0/parts/0/fileData/fileUri").asText()).isEqualTo(clean);
            assertThat(body.get().toString()).doesNotContain("tracking","local-test");
            assertThat(body.get().at("/generationConfig/responseMimeType").asText()).isEqualTo("application/json");
            assertThat(preview.sourceType()).isEqualTo(SourceType.YOUTUBE);
            assertThat(preview.sourceUrl()).isEqualTo(clean);
            assertThat(preview.extracted().ingredients().getFirst().quantity()).isNull();
            assertThat(preview.extracted().steps()).containsExactly("[01:12] 우유를 붓는다.");
            assertThatThrownBy(() -> client.extract(url)).hasMessage("error.aiQuota");
            verify(budget).reserve();
            verify(videos).checkedPublicUrl(url);
        } finally {server.stop(0);}
    }
}
