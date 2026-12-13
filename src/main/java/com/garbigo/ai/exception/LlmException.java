package com.garbigo.ai.exception;

/** The model could not be reached or refused. The message is safe to show the person. */
public class LlmException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int status;

    public LlmException(String message, int status) {
        super(message);
        this.status = status;
    }

    public int status() {
        return status;
    }
}
