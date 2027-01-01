package com.kitchenbridge.auth;

import com.kitchenbridge.common.AppException;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final UserAccountRepository users;
    private final PasswordEncoder passwords;
    private final TokenService tokens;
    private final LoginSessions sessions;
    private final AccountActions actions;
    private final String dummyHash;
    public AuthController(UserAccountRepository users, PasswordEncoder passwords, TokenService tokens,
                          LoginSessions sessions, AccountActions actions) {
        this.users = users; this.passwords = passwords; this.tokens = tokens;
        this.sessions = sessions; this.actions = actions;
        this.dummyHash = passwords.encode(UUID.randomUUID().toString());
    }
    public record SignupRequest(@NotBlank @Email @Size(max=254) String email,
                                @NotBlank @Size(min=8,max=72) String password,
                                @NotBlank @Size(max=80) String displayName) {}
    public record LoginRequest(@NotBlank @Email @Size(max=254) String email,
                               @NotBlank @Size(max=72) String password, boolean remember) {}
    public record UserView(Long id, String email, String displayName, boolean verified) {}
    public record LoginResponse(String accessToken, String tokenType, long expiresInSeconds, UserView user) {}
    public record Options(boolean mail) {}
    public record Proof(@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{43}") String code) {}
    public record Address(@NotBlank @Size(max=254) @Email String email) {}
    public record Reset(@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{43}") String code,
                        @NotBlank @Size(min=8,max=72) String password) {}
    public record Confirmation(@NotBlank @Size(max=72) String password, @AssertTrue boolean confirmed) {}

    private static String normalize(String s) { return s.strip().toLowerCase(Locale.ROOT); }
    static void checkSize(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72)
            throw AppException.badRequest("error.passwordLength");
    }
    private UserView view(UserAccount u) {
        return new UserView(u.id,u.email,u.displayName,actions.verified(u.id));
    }
    private LoginResponse signed(UserAccount user, String token) {
        return new LoginResponse(token, "Bearer", TokenService.LIFETIME_SECONDS, view(user));
    }
    static long owner(Jwt jwt) {
        if (jwt.getClaimAsString("sid")==null) throw new AppException(HttpStatus.FORBIDDEN, "error.authentication");
        return Long.parseLong(jwt.getSubject());
    }

    @GetMapping("/options")
    public Options options() { return new Options(actions.mailEnabled()); }

    @PostMapping("/signup") @ResponseStatus(HttpStatus.CREATED) @Transactional
    public UserView signup(@Valid @RequestBody SignupRequest request) {
        String email = normalize(request.email());
        checkSize(request.password());
        if (email.length()>254 || email.endsWith("@guest.kitchen.invalid")) throw AppException.badRequest("error.validation");
        if (users.existsByEmail(email)) throw AppException.conflict("error.emailExists");
        return view(users.save(new UserAccount(email, passwords.encode(request.password()),request.displayName().strip())));
    }

    @PostMapping("/login") @Transactional
    public LoginResponse login(@Valid @RequestBody LoginRequest r, HttpServletResponse response) {
        checkSize(r.password());
        var user = users.lockByEmail(normalize(r.email())).orElse(null);
        boolean invalid = user==null || user.passwordHash.equals("{device-only}");
        if (!passwords.matches(r.password(), invalid ? dummyHash : user.passwordHash) || invalid)
            throw new AppException(HttpStatus.UNAUTHORIZED, "error.badCredentials");
        return signed(user, sessions.start(user.id, r.remember(), response));
    }
    // Cookie authentication is only accepted here. Require a non-simple same-origin request.
    @PostMapping("/refresh") @Transactional(readOnly=true)
    public LoginResponse refresh(@CookieValue(name=LoginSessions.COOKIE,required=false) String cookie,
                                 @RequestHeader(name="X-KB-Session",defaultValue="") String header) {
        if (!"renew".equals(header)) throw new AppException(HttpStatus.FORBIDDEN,"error.authentication");
        var stored = sessions.resume(cookie);
        var user = users.findById(stored.userId()).orElseThrow(LoginSessions::expired);
        return signed(user,tokens.issue(user.id,stored.sid()));
    }

    @PostMapping("/logout") @Transactional @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@AuthenticationPrincipal Jwt jwt, HttpServletResponse response) {
        sessions.revoke(jwt.getClaimAsString("sid"),owner(jwt));
        LoginSessions.cookie(response, "");
    }

    @PostMapping("/verify/request") @ResponseStatus(HttpStatus.ACCEPTED)
    public void sendProof(@AuthenticationPrincipal Jwt jwt, Locale lang) {
        actions.request(owner(jwt), null, lang);
    }
    @PostMapping("/verify") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verify(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody Proof proof) {
        actions.verify(owner(jwt), proof.code());
    }
    @PostMapping("/password/request") @ResponseStatus(HttpStatus.ACCEPTED)
    public void sendReset(@Valid @RequestBody Address request, Locale lang) {
        actions.request(null, normalize(request.email()), lang);
    }
    @PostMapping("/password/reset") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset(@Valid @RequestBody Reset request) {
        actions.reset(request.code(),request.password());
    }
    public record Change(@NotBlank @Size(max=72) String current,@NotBlank @Size(min=8,max=72) String password) {}
    @PostMapping("/password/change") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void change(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody Change r, HttpServletResponse response) {
        actions.change(owner(jwt), r.current(), r.password());
        LoginSessions.cookie(response, "");
    }
    @DeleteMapping("/account") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void close(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody Confirmation r, HttpServletResponse response) {
        actions.erase(owner(jwt),r.password());
        LoginSessions.cookie(response,"");
    }
}
