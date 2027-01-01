package com.kitchenbridge.auth;

import com.kitchenbridge.common.AppException;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class LoginSessions {
    static final String COOKIE = "__Host-kb-session";
    private static final Duration REMEMBER = Duration.ofDays(14);
    private static final SecureRandom RANDOM = new SecureRandom();
    private final JdbcTemplate db;
    private final TokenService tokens;
    record Stored(String sid, long userId) {}

    public LoginSessions(JdbcTemplate db, TokenService tokens) {
        this.db = db;
        this.tokens = tokens;
    }

    static String randomKey() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
    static String digest(String key) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(key.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
    static void cookie(HttpServletResponse response, String secret) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(COOKIE, secret)
                .path("/").secure(true).httpOnly(true).sameSite("Strict")
                .maxAge(secret.isEmpty() ? Duration.ZERO : REMEMBER).build().toString());
    }
    static AppException expired() {
        return new AppException(HttpStatus.UNAUTHORIZED, "error.authentication");
    }
    String start(long id, boolean remember, HttpServletResponse response) {
        String sid = UUID.randomUUID().toString();
        String secret = remember ? randomKey() : "";
        Instant end = Instant.now().plusSeconds(remember ? REMEMBER.toSeconds() : TokenService.LIFETIME_SECONDS);
        db.update("delete from login_sessions where expires_at <= current_timestamp");
        db.update("insert into login_sessions(sid,user_id,refresh_digest,expires_at) values (?,?,?,?)",
                sid, id, remember ? digest(secret) : null, Timestamp.from(end));
        cookie(response, secret);
        return tokens.issue(id, sid);
    }
    // The browser-only credential has a fixed end date. Renewing a bearer token never extends it.
    Stored resume(String secret) {
        if (secret == null || !secret.matches("[A-Za-z0-9_-]{43}")) throw expired();
        return db.query("select sid,user_id from login_sessions where refresh_digest=? and expires_at>current_timestamp",
                (rs,n) -> new Stored(rs.getString(1), rs.getLong(2)), digest(secret))
                .stream().findFirst().orElseThrow(LoginSessions::expired);
    }
    void revoke(String sid, long id) {
        db.update("delete from login_sessions where sid=? and user_id=?", sid, id);
    }
    void revokeAll(long id) {
        db.update("delete from login_sessions where user_id=?", id);
    }
    public static boolean active(JdbcTemplate db, Jwt jwt) {
        if (jwt.getSubject() == null || !jwt.getSubject().matches("[1-9][0-9]{0,18}")) return false;
        long uid;
        try { uid = Long.parseLong(jwt.getSubject()); } catch (NumberFormatException invalid) { return false; }
        if ("guest".equals(jwt.getClaimAsString("kind")))
            return db.queryForObject("select count(*) from guest_credentials where user_id=?", Long.class, uid) == 1;
        String sid = jwt.getClaimAsString("sid");
        return sid != null && db.queryForObject(
                "select count(*) from login_sessions where sid=? and user_id=? and expires_at>current_timestamp",
                Long.class, sid, uid) == 1;
    }
}
