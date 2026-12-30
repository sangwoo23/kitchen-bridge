package com.kitchenbridge.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kitchenbridge.common.AppException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;

@Component
public class YouTubeClient {
    private final ObjectMapper mapper;
    private final String apiKey;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private static final Set<String> HOSTS = Set.of("youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com", "youtu.be", "www.youtu.be");
    public YouTubeClient(ObjectMapper mapper, @Value("${app.youtube-api-key}") String apiKey) { this.mapper = mapper; this.apiKey = apiKey; }
    public boolean configured() { return apiKey != null && !apiKey.isBlank(); }
    public String videoId(String url) {
        try {
            URI uri = URI.create(url);
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            if ((!"https".equalsIgnoreCase(uri.getScheme()) && !"http".equalsIgnoreCase(uri.getScheme()))
                    || !HOSTS.contains(host) || uri.getUserInfo() != null || uri.getPort() != -1)
                throw AppException.badRequest("error.youtubeUrl");
            String path = uri.getPath() == null ? "" : uri.getPath();
            String id = null;
            if (host.endsWith("youtu.be")) {
                id = path.startsWith("/") ? path.substring(1) : path;
            } else if (path.equals("/watch")) {
                String query = uri.getRawQuery() == null ? "" : uri.getRawQuery();
                for (String pair : query.split("&")) {
                    String[] parts = pair.split("=", 2);
                    if (parts.length == 2 && parts[0].equals("v")) id = URLDecoder.decode(parts[1], StandardCharsets.UTF_8);
                }
            } else if (path.startsWith("/shorts/") || path.startsWith("/embed/") || path.startsWith("/live/")) {
                String[] parts = path.split("/");
                if (parts.length == 3) id = parts[2];
            }
            if (id == null || !id.matches("[A-Za-z0-9_-]{11}")) throw AppException.badRequest("error.youtubeUrl");
            return id;
        } catch (IllegalArgumentException e) {
            throw AppException.badRequest("error.youtubeUrl");
        }
    }
    public String description(String url) {
        String id = videoId(url);
        if (!configured()) throw AppException.unavailable("error.youtubeKey");
        String key = URLEncoder.encode(apiKey, StandardCharsets.UTF_8);
        URI uri = URI.create("https://www.googleapis.com/youtube/v3/videos?part=snippet&id=" + id + "&key=" + key);
        try {
            HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(20)).GET().build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300)
                throw new AppException(HttpStatus.BAD_GATEWAY, "error.youtubeUpstream", response.statusCode());
            JsonNode items = mapper.readTree(response.body()).path("items");
            if (!items.isArray() || items.isEmpty()) throw AppException.notFound("error.youtubeNotFound");
            String description = items.get(0).path("snippet").path("description").asText("").trim();
            if (description.isBlank()) throw AppException.badRequest("error.youtubeEmpty");
            return description;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); throw AppException.unavailable("error.youtubeInterrupted");
        } catch (IOException e) {
            throw new AppException(HttpStatus.BAD_GATEWAY, "error.youtubeConnection");
        }
    }
}
