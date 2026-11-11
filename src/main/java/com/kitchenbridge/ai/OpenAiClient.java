package com.kitchenbridge.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.kitchenbridge.common.AppException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Component
public class OpenAiClient {
    private final ObjectMapper mapper;
    private final String apiKey;
    private final String model;
    private final URI endpoint;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    @Autowired
    public OpenAiClient(ObjectMapper mapper, @Value("${app.openai-api-key}") String apiKey,
                        @Value("${app.openai-model}") String model) {
        this(mapper, apiKey, model, URI.create("https://api.openai.com/v1/responses"));
    }
    OpenAiClient(ObjectMapper mapper, String apiKey, String model, URI endpoint) {
        this.mapper = mapper; this.apiKey = apiKey; this.model = model; this.endpoint = endpoint;
    }
    public JsonNode structured(String schemaName, String schemaJson, String instructions, String input) {
        if (apiKey == null || apiKey.isBlank()) throw AppException.unavailable("error.aiKey");
        try {
            ObjectNode body = mapper.createObjectNode();
            body.put("model", model);
            body.put("store", false);
            body.put("instructions", instructions);
            body.put("input", input);
            body.put("max_output_tokens", 8000);
            ObjectNode format = body.putObject("text").putObject("format");
            format.put("type", "json_schema"); format.put("name", schemaName); format.put("strict", true);
            format.set("schema", mapper.readTree(schemaJson));
            HttpRequest request = HttpRequest.newBuilder(endpoint)
                    .timeout(Duration.ofSeconds(90)).header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body))).build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300)
                throw new AppException(HttpStatus.BAD_GATEWAY, "error.aiUpstream", response.statusCode());
            JsonNode root = mapper.readTree(response.body());
            if (!"completed".equals(root.path("status").asText()))
                throw new AppException(HttpStatus.BAD_GATEWAY, "error.aiIncomplete");
            for (JsonNode output : root.path("output")) {
                for (JsonNode content : output.path("content")) {
                    if ("refusal".equals(content.path("type").asText()))
                        throw new AppException(HttpStatus.BAD_GATEWAY, "error.aiRefused");
                    if ("output_text".equals(content.path("type").asText())) return mapper.readTree(content.path("text").asText());
                }
            }
            throw new AppException(HttpStatus.BAD_GATEWAY, "error.aiNoResult");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw AppException.unavailable("error.aiInterrupted");
        } catch (IOException e) {
            throw new AppException(HttpStatus.BAD_GATEWAY, "error.aiConnection");
        }
    }
}
