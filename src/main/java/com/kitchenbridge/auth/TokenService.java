package com.kitchenbridge.auth;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import java.time.Instant;

@Service
public class TokenService {
    public static final long LIFETIME_SECONDS = 3600;
    private final JwtEncoder encoder;
    public TokenService(JwtEncoder encoder) { this.encoder = encoder; }
    public String issue(Long userId) {
        return issue(userId, null);
    }
    String issue(Long userId, String session) {
        Instant now = Instant.now();
        var builder = JwtClaimsSet.builder().subject(userId.toString()).issuedAt(now)
                .expiresAt(now.plusSeconds(LIFETIME_SECONDS));
        if (session == null) builder.claim("kind", "guest");
        else builder.claim("sid", session);
        var claims = builder.build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
