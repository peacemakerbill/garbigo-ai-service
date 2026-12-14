package com.garbigo.ai.exception;

/** A problem with a document that the assistant or the person can fix. The message is written to be read by either. */
public class DocumentException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int status;

    public DocumentException(String message) {
        this(message, 400);
    }

    public DocumentException(String message, int status) {
        super(message);
        this.status = status;
    }

    public DocumentException(String message, int status, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public int status() {
        return status;
    }
}
