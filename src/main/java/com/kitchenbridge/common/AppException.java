package com.kitchenbridge.common;

import org.springframework.http.HttpStatus;

public class AppException extends RuntimeException {
    private final HttpStatus status;
    private final Object[] args;
    public AppException(HttpStatus status, String messageCode, Object... args) {
        super(messageCode); this.status = status; this.args = args;
    }
    public HttpStatus status() { return status; }
    public Object[] args() { return args; }
    public static AppException badRequest(String code) { return new AppException(HttpStatus.BAD_REQUEST, code); }
    public static AppException notFound(String code) { return new AppException(HttpStatus.NOT_FOUND, code); }
    public static AppException conflict(String code) { return new AppException(HttpStatus.CONFLICT, code); }
    public static AppException unavailable(String code) { return new AppException(HttpStatus.SERVICE_UNAVAILABLE, code); }
}
