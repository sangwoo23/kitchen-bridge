package com.kitchenbridge.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kitchenbridge.common.AppException;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

@Component
public class AccountMail {
    private static final Logger log = LoggerFactory.getLogger(AccountMail.class);
    private final String apiKey, from;
    private final ObjectMapper mapper;
    private final ThreadPoolExecutor queue = new ThreadPoolExecutor(1,2,30,TimeUnit.SECONDS,new ArrayBlockingQueue<>(30));
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public AccountMail(@Value("${RESEND_API_KEY:}") String apiKey,
                       @Value("${KB_MAIL_FROM:}") String from,ObjectMapper mapper) {
        this.apiKey=apiKey;this.from=from;this.mapper=mapper;
    }
    public boolean enabled(){ return !apiKey.isBlank() && !from.isBlank(); }
    public void enqueue(Runnable work) {
        try {
            queue.execute(()-> {
                try { work.run(); }
                catch (RuntimeException ex) { log.warn("Account mail skipped. Check delivery configuration."); }
            });
        } catch(RejectedExecutionException ex) { throw AppException.unavailable("error.mailOff"); }
    }
    @PreDestroy public void close(){queue.shutdownNow();}
    public void send(String address, String code, boolean reset, Locale lang) {
        boolean ja = "ja".equals(lang.getLanguage());
        String title = reset ? (ja?"パスワードの再設定":"비밀번호 재설정") : (ja?"メールアドレスの確認":"이메일 인증");
        String instructions = ja ? "このコードをアプリに貼り付けてください。有効期限は15分です。心当たりがない場合は無視してください。"
                              : "아래 코드를 15분 안에 앱에 붙여넣으세요. 요청한 적이 없다면 메일을 무시하세요.";
        try {
            var payload=Map.of("from",from,"to",List.of(address),"subject","Kitchen Bridge · "+title,
                    "text",instructions+"\n\n"+code);
            var req=HttpRequest.newBuilder(URI.create("https://api.resend.com/emails"))
                    .header("Authorization","Bearer "+apiKey).header("Content-Type","application/json")
                    .header("User-Agent","KitchenBridge/1.0")
                    .timeout(Duration.ofSeconds(12))
                    .POST(HttpRequest.BodyPublishers.ofByteArray(mapper.writeValueAsBytes(payload))).build();
            int status=client.send(req,HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status/100!=2) log.warn("Account mail delivery failed (HTTP {})",status);
        } catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
          catch (java.io.IOException ex) { log.warn("Account mail delivery unavailable"); }
    }
}
