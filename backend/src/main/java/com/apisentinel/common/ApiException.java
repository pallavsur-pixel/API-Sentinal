package com.apisentinel.common;

public class ApiException extends RuntimeException {
    private final int status;
    private ApiException(String message, int status) { super(message); this.status = status; }
    public int getStatus() { return status; }
    public static final class Conflict extends ApiException { public Conflict(String message) { super(message, 409); } }
    public static final class NotFound extends ApiException { public NotFound(String message) { super(message, 404); } }
    public static final class Invalid extends ApiException { public Invalid(String message) { super(message, 400); } }
}
