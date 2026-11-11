package com.kitchenbridge.auth;

import com.kitchenbridge.common.AppException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final UserAccountRepository users;
    private final PasswordEncoder passwords;
    private final TokenService tokens;
    public AuthController(UserAccountRepository users, PasswordEncoder passwords, TokenService tokens) {
        this.users = users; this.passwords = passwords; this.tokens = tokens;
    }
    public record SignupRequest(@NotBlank @Email @Size(max = 254) String email,
                                @NotBlank @Size(min = 8, max = 72) String password,
                                @NotBlank @Size(max = 80) String displayName) {}
    public record LoginRequest(@NotBlank @Email @Size(max = 254) String email,
                               @NotBlank @Size(max = 72) String password) {}
    public record UserView(Long id, String email, String displayName) {}
    public record LoginResponse(String accessToken, String tokenType, long expiresInSeconds, UserView user) {}

    @PostMapping("/signup") @ResponseStatus(HttpStatus.CREATED) @Transactional
    public UserView signup(@Valid @RequestBody SignupRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72)
            throw AppException.badRequest("error.passwordLength");
        if (users.existsByEmail(email)) throw AppException.conflict("error.emailExists");
        UserAccount user = users.save(new UserAccount(email, passwords.encode(request.password()), request.displayName().trim()));
        return new UserView(user.id, user.email, user.displayName);
    }
    @PostMapping("/login") @Transactional(readOnly = true)
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        UserAccount user = users.findByEmail(request.email().trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new AppException(HttpStatus.UNAUTHORIZED, "error.badCredentials"));
        if (user.passwordHash.equals("{device-only}") || request.password().getBytes(StandardCharsets.UTF_8).length > 72 || !passwords.matches(request.password(), user.passwordHash))
            throw new AppException(HttpStatus.UNAUTHORIZED, "error.badCredentials");
        return new LoginResponse(tokens.issue(user.id), "Bearer", TokenService.LIFETIME_SECONDS,
                new UserView(user.id, user.email, user.displayName));
    }
}
