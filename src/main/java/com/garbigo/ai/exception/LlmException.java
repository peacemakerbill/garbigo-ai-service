package com.garbigo.ai.exception;

/**
 * The model could not be reached or refused. The message is safe to show the person. The detail is what the provider
 * said, kept for the administrator's test screen and the log, and never shown in the chat.
 */
public class LlmException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int status;
    private final String detail;

    public LlmException(String message, int status) {
        this(message, status, "");
    }

    public LlmException(String message, int status, String detail) {
        super(message);
        this.status = status;
        this.detail = detail == null ? "" : detail;
    }

    public int status() {
        return status;
    }

    public String detail() {
        return detail;
    }
}
