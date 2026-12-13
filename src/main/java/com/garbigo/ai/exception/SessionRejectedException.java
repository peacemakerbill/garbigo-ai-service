package com.garbigo.ai.exception;

/** The sign in is not accepted. The message is safe to show the person. */
public class SessionRejectedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public SessionRejectedException(String message) {
        super(message);
    }
}
