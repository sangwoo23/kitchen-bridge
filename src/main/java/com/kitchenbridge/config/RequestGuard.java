package com.kitchenbridge.config;

import jakarta.servlet.*;
import org.springframework.core.annotation.Order;
import org.springframework.core.Ordered;
import org.springframework.http.MediaType;
import java.io.ByteArrayInputStream;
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
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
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

    private static final int MAX_BODY=512_000;
    private void reject(HttpServletResponse res,int status,String ko,String ja,String en,Locale locale) throws IOException {
        res.setStatus(status);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding("UTF-8");
        String msg=switch (locale.getLanguage()) { case "ja" -> ja; case "en" -> en; default -> ko; };
        res.getWriter().write("{\"status\":"+status+",\"message\":\""+msg+"\"}");
    }
    private void tooLarge(HttpServletResponse res,Locale locale) throws IOException {
        reject(res,413,"내용을 줄여 주세요.","入力内容を短くしてください。","Request is too large.",locale);
    }

    @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain)
            throws IOException,ServletException {
        String path=req.getRequestURI().substring(req.getContextPath().length());
        if(!path.startsWith("/api/")) {chain.doFilter(req,res);return;}
        res.setHeader("Cache-Control","no-store");
        if(req.getContentLengthLong()>MAX_BODY) {tooLarge(res,req.getLocale());return;}
        if(!"GET".equals(req.getMethod()) && !"HEAD".equals(req.getMethod())) {
            boolean auth=path.startsWith("/api/auth/");
            if(auth && "cross-site".equals(req.getHeader("Sec-Fetch-Site"))) {
                reject(res,403,"요청을 확인해 주세요.","リクエストを確認してください。","Request denied.",req.getLocale());return;
            }
            String ip=req.getRemoteAddr();
            if(!accept((auth?"login:":"write:")+ip,auth?30:120)
                    || (auth && path.endsWith("/request") && !accept("mail:"+ip,5))) {
                res.setHeader("Retry-After","60");
                reject(res,429,"잠시 후 다시 시도해 주세요.","少し待ってからお試しください。","Please try again later.",req.getLocale());return;
            }
            if (req.getContentLengthLong()<0 && req.getContentType()!=null &&
                    (req.getContentType().toLowerCase(Locale.ROOT).startsWith("application/json") || req.getContentType().toLowerCase(Locale.ROOT).contains("+json"))) {
                // Bound chunked payloads before Jackson deserializes them.
                byte[] data=req.getInputStream().readNBytes(MAX_BODY+1);
                if(data.length>MAX_BODY){tooLarge(res,req.getLocale());return;}
                req=new HttpServletRequestWrapper(req) {
                    final ByteArrayInputStream buffer=new ByteArrayInputStream(data);
                    @Override public ServletInputStream getInputStream() {
                        return new ServletInputStream() {
                            public int read(){return buffer.read();}
                            public int read(byte[] b,int off,int len){return buffer.read(b,off,len);}
                            public boolean isFinished(){return buffer.available()==0;}
                            public boolean isReady(){return true;}
                            public void setReadListener(ReadListener l){throw new UnsupportedOperationException();}
                        };
                    }
                };
            }
        }
        chain.doFilter(req,res);
    }
    public void checkAi(Jwt jwt) {
        if (jwt == null || !allowsAi(jwt.getSubject()))
            throw new com.kitchenbridge.common.AppException(org.springframework.http.HttpStatus.FORBIDDEN, "error.aiAccess");
        if (!accept("ai:" + jwt.getSubject(), 6))
            throw new com.kitchenbridge.common.AppException(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS, "error.aiRate");
    }
}
