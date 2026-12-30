package com.kitchenbridge.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kitchenbridge.common.Messages;
import com.kitchenbridge.config.RequestGuard;
import com.kitchenbridge.recipe.RecipeService;
import com.kitchenbridge.recipe.SourceType;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ExtractionFlowTest {
    @Test void explicitAccountOnlyAndNoCallsOnFeatureCheck() {
        var service = mock(AiService.class);
        var budget = mock(AiCallBudget.class);
        var video = mock(GeminiVideoClient.class);
        var controller = new AiController(service, new RequestGuard("9"), budget, video);
        var other = Jwt.withTokenValue("test").header("alg", "none").subject("8").build();
        var owner = Jwt.withTokenValue("test").header("alg", "none").subject("9").build();
        assertThat(controller.features(other)).isEqualTo(new AiController.Features(false, false, false, 0, false));
        assertThatThrownBy(() -> controller.text(other, new AiService.TextRequest("rice"))).hasMessage("error.aiAccess");
        assertThatThrownBy(() -> controller.video(other, new AiService.YoutubeRequest("https://youtu.be/abcdefghijk"))).hasMessage("error.aiAccess");
        verifyNoInteractions(service, budget, video);
        when(video.ready()).thenReturn(true);
        when(service.textReady()).thenReturn(true);
        when(service.youtubeReady()).thenReturn(true);
        when(budget.remaining()).thenReturn(2);
        assertThat(controller.features(owner)).isEqualTo(new AiController.Features(true, true, true, 2, true));
        verify(budget, never()).reserve();
    }

    @Test void youtubeUsesOnlyDescriptionAndDoesNotPersistThePreview() throws Exception {
        String url = "https://youtu.be/abcdefghijk";
        String description = "Rice 200 g";
        var ai = mock(OpenAiClient.class);
        var yt = mock(YouTubeClient.class);
        var mapper = new ObjectMapper();
        var recipes = mock(RecipeService.class);
        var messages = mock(Messages.class);
        when(messages.languageName()).thenReturn("English");
        when(yt.description(url)).thenReturn(description);
        when(ai.structured(eq("recipe_extraction"), anyString(), anyString(), eq(description)))
                .thenReturn(mapper.readTree("""
                {"servings":null,"ingredients":[{"name":"Rice","quantity":200,"unit":"g","note":null}],"steps":[]}
                """));
        try (var validators = Validation.buildDefaultValidatorFactory()) {
            var service = new AiService(ai, yt, recipes, mapper, validators.getValidator(), messages);
            var result = service.youtube(url);
            assertThat(result.sourceType()).isEqualTo(SourceType.YOUTUBE);
            assertThat(result.sourceText()).isEqualTo(description);
            assertThat(result.sourceUrl()).isEqualTo(url);
            assertThat(result.extracted().servings()).isNull();
            assertThat(result.extracted().ingredients().getFirst().quantity()).isEqualByComparingTo("200");
            verifyNoInteractions(recipes);
        }
    }
}
