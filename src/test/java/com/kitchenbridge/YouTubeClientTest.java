package com.kitchenbridge;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kitchenbridge.ai.YouTubeClient;
import com.kitchenbridge.common.AppException;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class YouTubeClientTest {
    private final YouTubeClient client = new YouTubeClient(new ObjectMapper(), "");
    @Test void acceptsOnlyRecognizedVideoUrls() {
        assertThat(client.videoId("https://www.youtube.com/watch?v=abcdefghijk&t=3")).isEqualTo("abcdefghijk");
        assertThat(client.videoId("https://youtu.be/abcdefghijk?si=xyz")).isEqualTo("abcdefghijk");
        assertThat(client.videoId("https://youtube.com/shorts/abcdefghijk")).isEqualTo("abcdefghijk");
        assertThatThrownBy(() -> client.videoId("https://youtube.com.evil.test/watch?v=abcdefghijk")).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> client.videoId("http://127.0.0.1/watch?v=abcdefghijk")).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> client.videoId("https://youtube.com/watch?v=too-short")).isInstanceOf(AppException.class);
    }
    @Test void missingApiKeyProducesClearError() {
        assertThatThrownBy(() -> client.description("https://youtu.be/abcdefghijk"))
                .isInstanceOf(AppException.class).hasMessage("error.youtubeKey");
    }
}
