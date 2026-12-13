package com.garbigo.ai.exception;

/** A problem the person can be told about. The message is written for them. */
public class ApiException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int status;

    public ApiException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int status() {
        return status;
    }

    public static ApiException badRequest(String message) {
        return new ApiException(400, message);
    }

    public static ApiException notFound(String message) {
        return new ApiException(404, message);
    }

    public static ApiException conflict(String message) {
        return new ApiException(409, message);
    }

    public static ApiException gone(String message) {
        return new ApiException(410, message);
    }

    public static ApiException unavailable(String message) {
        return new ApiException(503, message);
    }
}
