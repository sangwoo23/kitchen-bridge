package com.kitchenbridge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kitchenbridge.ai.OpenAiClient;
import com.kitchenbridge.ai.YouTubeClient;
import com.kitchenbridge.auth.GuestCredentialRepository;
import com.kitchenbridge.recipe.RecipeRepository;
import com.kitchenbridge.recipe.RecipeVersionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import java.util.UUID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:kitchen_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "springdoc.api-docs.enabled=true","springdoc.swagger-ui.enabled=true",
        "app.ai-allowed-user-ids=1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24"
})
class KitchenBridgeIntegrationTest {
    private static final String SIGNING_KEY = UUID.randomUUID().toString();
    @org.springframework.test.context.DynamicPropertySource
    static void configureTestKey(org.springframework.test.context.DynamicPropertyRegistry registry) {
        registry.add("app.jwt-secret", () -> SIGNING_KEY);
    }
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired RecipeRepository recipes;
    @Autowired RecipeVersionRepository versions;
    @Autowired GuestCredentialRepository guestCredentials;
    @MockBean OpenAiClient ai;
    @MockBean YouTubeClient youtube;

    private JsonNode postJson(String path, String token, String json, int expectedStatus) throws Exception {
        var request = post(path).contentType(MediaType.APPLICATION_JSON).content(json);
        if (token != null) request.header("Authorization", "Bearer " + token);
        var result = mvc.perform(request).andExpect(status().is(expectedStatus)).andReturn();
        return result.getResponse().getContentAsString().isEmpty() ? null : mapper.readTree(result.getResponse().getContentAsString());
    }
    private String user() throws Exception {
        String password = UUID.randomUUID().toString();
        String email = UUID.randomUUID() + "@example.com";
        postJson("/api/auth/signup", null, mapper.writeValueAsString(java.util.Map.of("email",email,"password",password,"displayName","테스트")), 201);
        return postJson("/api/auth/login", null, mapper.writeValueAsString(java.util.Map.of("email",email,"password",password)), 200).path("accessToken").asText();
    }
    private String createBody() {
        return """
            {"sourceType":"TEXT","sourceText":"닭 300g, 소금 약간","sourceUrl":null,
             "content":{"name":"내 닭요리","category":"한식","servings":2,
             "ingredients":[{"name":"닭","quantity":300,"unit":"g","note":null},
                            {"name":"소금","quantity":null,"unit":null,"note":"약간"}],
             "steps":["닭을 볶는다"],"changeNote":"처음 저장"}}
            """;
    }
    @Test
    void fullFlowPreservesOriginalAndIsolatesOwners() throws Exception {
        String first = user(), second = user();
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/recipes']").exists());
        mvc.perform(get("/api/recipes")).andExpect(status().isUnauthorized());
        JsonNode created = postJson("/api/recipes", first, createBody(), 201);
        long id = created.path("id").asLong();
        assertThat(created.path("version").path("name").asText()).isEqualTo("내 닭요리");
        mvc.perform(get("/api/recipes/" + id).header("Authorization", "Bearer " + second)).andExpect(status().isNotFound());
        mvc.perform(get("/api/recipes").queryParam("ingredient","닭").queryParam("category","한식")
                .header("Authorization", "Bearer " + first)).andExpect(status().isOk()).andExpect(jsonPath("$.totalItems").value(1));
        mvc.perform(get("/api/recipes").queryParam("ingredient","소고기").header("Authorization", "Bearer " + first))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalItems").value(0));
        JsonNode scale = postJson("/api/recipes/" + id + "/scale", first, "{\"targetServings\":4}", 200);
        assertThat(scale.path("ingredients").get(0).path("quantity").decimalValue()).isEqualByComparingTo("600");
        assertThat(scale.path("ingredients").get(1).path("quantity").isNull()).isTrue();
        JsonNode scaledByIngredient = postJson("/api/recipes/" + id + "/scale", first, "{\"ingredientIndex\":0,\"targetQuantity\":450}", 200);
        assertThat(scaledByIngredient.path("servings").decimalValue()).isEqualByComparingTo("3");
        postJson("/api/recipes/" + id + "/scale", first, "{\"ingredientIndex\":1,\"targetQuantity\":10}", 400);
        postJson("/api/recipes/" + id + "/scale", first, "{\"targetServings\":4,\"ingredientIndex\":0,\"targetQuantity\":450}", 400);
        assertThat(versions.findByRecipeIdOrderByVersionNoDesc(id)).hasSize(1); // preview never saves
        String update = """
          {"expectedVersionNo":1,"content":{"name":"내가 수정한 닭요리","category":"한식","servings":2,
           "ingredients":[{"name":"닭","quantity":400,"unit":"g","note":null}],
           "steps":["푹 익힌다"],"changeNote":"중량 변경"}}
          """;
        mvc.perform(put("/api/recipes/" + id).header("Authorization", "Bearer " + first)
                .contentType(MediaType.APPLICATION_JSON).content(update)).andExpect(status().isOk())
                .andExpect(jsonPath("$.currentVersionNo").value(2));
        mvc.perform(put("/api/recipes/" + id).header("Authorization", "Bearer " + first)
                .contentType(MediaType.APPLICATION_JSON).content(update)).andExpect(status().isConflict());
        mvc.perform(get("/api/recipes/" + id + "/versions/1").header("Authorization", "Bearer " + first))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version.name").value("내 닭요리"))
                .andExpect(jsonPath("$.version.ingredients[0].quantity").value(300));
        JsonNode restored = postJson("/api/recipes/" + id + "/versions/1/restore", first, "{\"expectedVersionNo\":2}", 200);
        assertThat(restored.path("currentVersionNo").asInt()).isEqualTo(3);
        assertThat(restored.path("version").path("name").asText()).isEqualTo("내 닭요리");
        assertThat(restored.path("sourceText").asText()).isEqualTo("닭 300g, 소금 약간");
        assertThat(versions.findByRecipeIdOrderByVersionNoDesc(id)).hasSize(3);
        mvc.perform(delete("/api/recipes/" + id).header("Authorization", "Bearer " + first)).andExpect(status().isNoContent());
        mvc.perform(get("/api/recipes/" + id).header("Authorization", "Bearer " + first)).andExpect(status().isNotFound());
        assertThat(recipes.findById(id).orElseThrow().deletedAt).isNotNull();
        assertThat(versions.findByRecipeIdOrderByVersionNoDesc(id)).hasSize(3);
    }
    @Test
    void aiPreviewsAreNotSavedOrApplied() throws Exception {
        String token = user();
        when(ai.structured(eq("recipe_extraction"), anyString(), anyString(), anyString())).thenReturn(mapper.readTree("""
          {"servings":null,"ingredients":[{"name":"닭","quantity":300,"unit":"g","note":null}],"steps":[]}
          """));
        JsonNode extracted = postJson("/api/extractions/text", token, "{\"text\":\"닭 300g\"}", 200);
        assertThat(extracted.path("extracted").has("name")).isFalse();
        assertThat(extracted.path("extracted").path("servings").isNull()).isTrue();
        JsonNode created = postJson("/api/recipes", token, createBody(), 201);
        long id = created.path("id").asLong();
        when(ai.structured(eq("ingredient_alternatives"), anyString(), anyString(), anyString())).thenReturn(mapper.readTree("""
          {"alternatives":[{"name":"두부","reason":"단백질 재료","caution":"식감이 다름"}]}
          """));
        JsonNode suggestions = postJson("/api/recipes/" + id + "/substitutions", token, "{\"ingredientIndex\":0}", 200);
        assertThat(suggestions.path("alternatives").get(0).path("name").asText()).isEqualTo("두부");
        assertThat(versions.findByRecipeIdOrderByVersionNoDesc(id)).hasSize(1);
        mvc.perform(get("/api/recipes/" + id).header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.version.ingredients[0].name").value("닭"));
    }

    @Test
    void supportsThreeLanguagesAndTranslationWithoutModifyingRecipes() throws Exception {
        mvc.perform(get("/api/languages")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3));
        mvc.perform(get("/api/i18n").header("Accept-Language", "ja"))
                .andExpect(status().isOk()).andExpect(header().string("Content-Language", "ja"))
                .andExpect(jsonPath("$.language").value("ja")).andExpect(jsonPath("$.labels.save").value("保存"));
        mvc.perform(get("/api/i18n").header("Accept-Language", "en-US,en;q=0.9"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.language").value("en"))
                .andExpect(jsonPath("$.labels.save").value("Save"));
        mvc.perform(get("/api/i18n").header("Accept-Language", "fr"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.language").value("ko"));
        mvc.perform(get("/api/recipes").header("Accept-Language", "ja"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value("ログインが必要か、認証の有効期限が切れています。"));
        mvc.perform(post("/api/auth/login").header("Accept-Language", "ja").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("入力内容を確認してください。"))
                .andExpect(jsonPath("$.details[0]").value(org.hamcrest.Matchers.containsString("空欄にはできません。")));

        String token = user();
        when(ai.structured(eq("recipe_extraction"), anyString(), anyString(), anyString())).thenReturn(mapper.readTree("""
          {"servings":null,"ingredients":[{"name":"chicken","quantity":300,"unit":"g","note":null}],"steps":[]}
          """));
        mvc.perform(post("/api/extractions/text").header("Authorization", "Bearer " + token)
                .header("Accept-Language", "en").contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\":\"닭 300g\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.sourceText").value("닭 300g"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("preview")));
        verify(ai).structured(eq("recipe_extraction"), anyString(), contains("English"), eq("닭 300g"));
        long id = postJson("/api/recipes", token, createBody(), 201).path("id").asLong();
        when(ai.structured(eq("recipe_translation"), anyString(), anyString(), anyString())).thenReturn(mapper.readTree("""
          {"name":"私の鶏料理","category":"韓国料理","ingredients":[
            {"index":0,"name":"鶏肉","note":null},{"index":1,"name":"塩","note":"少々"}],
           "steps":[{"index":0,"text":"鶏肉を炒める"}]}
          """));
        mvc.perform(post("/api/recipes/" + id + "/translations").header("Authorization", "Bearer " + token)
                .header("Accept-Language", "ja"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.targetLanguage").value("ja"))
                .andExpect(jsonPath("$.name").value("私の鶏料理"))
                .andExpect(jsonPath("$.ingredients[0].quantity").value(300))
                .andExpect(jsonPath("$.ingredients[0].unit").value("g"));
        verify(ai).structured(eq("recipe_translation"), anyString(), contains("Japanese"), anyString());
        assertThat(versions.findByRecipeIdOrderByVersionNoDesc(id)).hasSize(1);
        mvc.perform(get("/api/recipes/" + id).header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.version.name").value("내 닭요리"));

        when(ai.structured(eq("recipe_translation"), anyString(), anyString(), anyString())).thenReturn(mapper.readTree("""
          {"name":"鶏料理","category":"韓国料理","ingredients":[],"steps":[]}
          """));
        mvc.perform(post("/api/recipes/" + id + "/translations").header("Authorization", "Bearer " + token)
                .header("Accept-Language", "en"))
                .andExpect(status().isBadGateway()).andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("different number")));
        assertThat(versions.findByRecipeIdOrderByVersionNoDesc(id)).hasSize(1);
    }

    @Test
    void guestInstallationsAreIsolatedAndCanRenewWithoutSigningUp() throws Exception {
        JsonNode first = postJson("/api/auth/guest", null, "{}", 201);
        JsonNode second = postJson("/api/auth/guest", null, "{}", 201);
        String secret = first.path("deviceSecret").asText();
        String firstToken = first.path("accessToken").asText();
        String secondToken = second.path("accessToken").asText();
        assertThat(secret).hasSize(43).isNotEqualTo(second.path("deviceSecret").asText());
        assertThat(first.path("user").has("email")).isFalse();

        long recipeId = postJson("/api/recipes", firstToken, createBody(), 201).path("id").asLong();
        mvc.perform(get("/api/recipes/" + recipeId).header("Authorization", "Bearer " + secondToken))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/recipes").header("Authorization", "Bearer " + secondToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalItems").value(0));

        JsonNode renewed = postJson("/api/auth/guest/token", null,
                mapper.writeValueAsString(java.util.Map.of("deviceSecret", secret)), 200);
        assertThat(renewed.path("user").path("id").asLong()).isEqualTo(first.path("user").path("id").asLong());
        mvc.perform(get("/api/recipes/" + recipeId).header("Authorization", "Bearer " + renewed.path("accessToken").asText()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version.name").value("내 닭요리"));
        postJson("/api/auth/guest/token", null, "{\"deviceSecret\":\"" + "A".repeat(43) + "\"}", 401);
        postJson("/api/auth/guest/token", null, "{\"deviceSecret\":\"short\"}", 400);

        var stored = guestCredentials.findAll();
        assertThat(stored).hasSizeGreaterThanOrEqualTo(2);
        assertThat(stored).allSatisfy(value -> {
            assertThat(value.tokenHash).hasSize(64).isNotEqualTo(secret);
        });
    }

    @Test void rejectsInvalidSourcesAndStaleDelete() throws Exception {
        String token = user();
        var data = (com.fasterxml.jackson.databind.node.ObjectNode)mapper.readTree(createBody());
        data.put("sourceUrl", "file:///offline.txt");
        postJson("/api/recipes",token,data.toString(),400);
        data.put("sourceUrl", "https://example.org/menu");
        long id = postJson("/api/recipes",token,data.toString(),201).path("id").asLong();
        mvc.perform(delete("/api/recipes/"+id+"?expectedVersionNo=4").header("Authorization","Bearer "+token))
            .andExpect(status().isConflict());
        mvc.perform(get("/api/recipes?size=1").header("Authorization","Bearer "+token))
            .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].ingredients[0].name").isNotEmpty());
    }
    @Test void aiClosedUnlessExplicitlyAllowed() {
        var guard=new com.kitchenbridge.config.RequestGuard("");
        assertThat(guard.allowsAi("1")).isFalse();
        assertThat(new com.kitchenbridge.config.RequestGuard("3, 8").allowsAi("8")).isTrue();
    }
}
