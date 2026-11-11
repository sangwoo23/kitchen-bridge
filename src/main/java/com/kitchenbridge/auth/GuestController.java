package com.kitchenbridge.auth;

import com.kitchenbridge.common.AppException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@RestController
@RequestMapping("/api/auth/guest")
public class GuestController {
    private static final String DEVICE_ONLY_PASSWORD = "{device-only}";
    private final UserAccountRepository users;
    private final GuestCredentialRepository credentials;
    private final TokenService tokens;
    private final SecureRandom random = new SecureRandom();
    public GuestController(UserAccountRepository users, GuestCredentialRepository credentials, TokenService tokens) {
        this.users = users; this.credentials = credentials; this.tokens = tokens;
    }
    public record GuestUser(Long id, String displayName) {}
    public record StartResponse(String deviceSecret, String accessToken, String tokenType, long expiresInSeconds, GuestUser user) {}
    public record TokenRequest(@NotBlank @Pattern(regexp = "^[A-Za-z0-9_-]{43}$") String deviceSecret) {}
    public record TokenResponse(String accessToken, String tokenType, long expiresInSeconds, GuestUser user) {}

    @PostMapping @ResponseStatus(HttpStatus.CREATED) @Transactional
    public StartResponse start() {
        byte[] randomBytes = new byte[32];
        random.nextBytes(randomBytes);
        String deviceSecret = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        // 별도의 가입 없이도 기존 레시피 소유자 구조를 사용할 수 있게 내부 계정을 만든다.
        String internalEmail = "guest+" + UUID.randomUUID() + "@guest.kitchen.invalid";
        UserAccount user = users.save(new UserAccount(internalEmail, DEVICE_ONLY_PASSWORD, "Guest"));
        credentials.save(new GuestCredential(user, hash(deviceSecret)));
        return new StartResponse(deviceSecret, tokens.issue(user.getId()), "Bearer", TokenService.LIFETIME_SECONDS,
                new GuestUser(user.getId(), user.getDisplayName()));
    }
    @PostMapping("/token") @Transactional(readOnly = true)
    public TokenResponse token(@Valid @RequestBody TokenRequest request) {
        GuestCredential credential = credentials.findByTokenHash(hash(request.deviceSecret()))
                .orElseThrow(() -> new AppException(HttpStatus.UNAUTHORIZED, "error.guestCredentials"));
        UserAccount user = credential.user;
        return new TokenResponse(tokens.issue(user.getId()), "Bearer", TokenService.LIFETIME_SECONDS,
                new GuestUser(user.getId(), user.getDisplayName()));
    }
    private String hash(String secret) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }
}
