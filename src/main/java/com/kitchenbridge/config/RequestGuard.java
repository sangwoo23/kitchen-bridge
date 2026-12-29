package com.kitchenbridge.config;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/** Single-instance safety cap. Add an edge limiter before opening sign-ups at scale. */
@Component
public class RequestGuard extends OncePerRequestFilter {
    private record Count(long window, int hits) {}
    private final Map<String, Count> counters = new LinkedHashMap<>();
    private final Set<String> allowed;

    public RequestGuard(@Value("${app.ai-allowed-user-ids:}") String ids) {
        allowed = Arrays.stream(ids.split(",")).map(String::trim)
                .filter(s -> s.matches("[0-9]+")).collect(Collectors.toUnmodifiableSet());
    }

    public boolean allowsAi(String user) { return allowed.contains(user); }

    private synchronized boolean accept(String key, int cap) {
        long minute = TimeUnit.NANOSECONDS.toMinutes(System.nanoTime());
        Count v = counters.get(key);
        if (v == null || v.window() != minute) {
            if (counters.size() >= 8192) {
                counters.values().removeIf(x -> x.window() != minute);
                if (counters.size() >= 8192) return false;
            }
            counters.put(key, new Count(minute, 1));
            return true;
        }
        if (v.hits() >= cap) return false;
        counters.put(key, new Count(minute, v.hits()+1));
        return true;
    }

    @Override protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res,
                                               FilterChain chain) throws IOException, ServletException {
        if (req.getContentLengthLong() > 512000) { res.sendError(413); return; }
        String path = req.getServletPath();
        if (path.isEmpty()) path = req.getRequestURI().substring(req.getContextPath().length());
        if (path.startsWith("/api/") && !"GET".equals(req.getMethod())) {
            boolean login = path.startsWith("/api/auth/");
            if (!accept((login ? "login:" : "write:") + req.getRemoteAddr(), login ? 30 : 120)) {
                res.setHeader("Retry-After", "60");
                res.setStatus(429);
                return;
            }
        }
        chain.doFilter(req, res);
    }
    public void checkAi(Jwt jwt) {
        if (jwt == null || !allowsAi(jwt.getSubject()))
            throw new com.kitchenbridge.common.AppException(org.springframework.http.HttpStatus.FORBIDDEN, "error.aiAccess");
        if (!accept("ai:" + jwt.getSubject(), 6))
            throw new com.kitchenbridge.common.AppException(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS, "error.aiRate");
    }
}
