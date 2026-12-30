package com.kitchenbridge.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kitchenbridge.common.AppException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import static org.assertj.core.api.Assertions.*;

class OpenAiClientTest {
    private final AiCallBudget budget = org.mockito.Mockito.mock(AiCallBudget.class);
    @Test
    void sendsStructuredResponsesRequestAndReadsTextAfterOtherOutputItems() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        AtomicReference<JsonNode> body = new AtomicReference<>();
        AtomicReference<String> authorization = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/responses", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            body.set(mapper.readTree(exchange.getRequestBody()));
            String response = """
                {"status":"completed","output":[{"type":"reasoning","content":[]},
                 {"type":"message","content":[{"type":"output_text","text":"{\\\"ingredients\\\":[\\\"닭\\\"]}"}]}]}
                """;
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        try {
            URI endpoint = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/v1/responses");
            OpenAiClient client = new OpenAiClient(mapper, "test-key", "test-model", endpoint, budget);
            JsonNode result = client.structured("recipe", "{\"type\":\"object\",\"properties\":{},\"additionalProperties\":false}", "instructions", "닭 300g");
            org.mockito.Mockito.verify(budget).reserve();
            assertThat(body.get().path("max_output_tokens").asInt()).isEqualTo(4000);
            assertThat(result.path("ingredients").get(0).asText()).isEqualTo("닭");
            assertThat(authorization.get()).isEqualTo("Bearer test-key");
            assertThat(body.get().path("model").asText()).isEqualTo("test-model");
            assertThat(body.get().path("store").asBoolean()).isFalse();
            assertThat(body.get().path("input").asText()).isEqualTo("닭 300g");
            assertThat(body.get().path("text").path("format").path("type").asText()).isEqualTo("json_schema");
            assertThat(body.get().path("text").path("format").path("strict").asBoolean()).isTrue();
        } finally { server.stop(0); }
    }
    @Test void missingKeyFailsBeforeNetworkRequest() {
        OpenAiClient client = new OpenAiClient(new ObjectMapper(), "", "model", URI.create("http://127.0.0.1:1"), budget);
        assertThatThrownBy(() -> client.structured("x", "{}", "test", "text"))
                .isInstanceOf(AppException.class).hasMessage("error.aiKey");
    }

    @Test void oversizedInputDoesNotSpendQuota() {
        var client = new OpenAiClient(new ObjectMapper(), "test-key", "model", URI.create("http://127.0.0.1:1"), budget);
        assertThatThrownBy(() -> client.structured("x", "{}", "test", "가".repeat(8001)))
                .isInstanceOf(AppException.class).hasMessage("error.aiSize");
        org.mockito.Mockito.verifyNoInteractions(budget);
    }
}
