package com.garbigo.ai.mail;

/** An email that cannot be sent, with a reason written for the person or the assistant to read. */
public class EmailException extends RuntimeException {

    private final int status;

    public EmailException(String message) {
        this(message, 400);
    }

    public EmailException(String message, int status) {
        super(message);
        this.status = status;
    }

    public int status() {
        return status;
    }
}
