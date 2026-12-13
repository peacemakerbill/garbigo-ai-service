package com.garbigo.ai.security;

/** The sign in is not accepted. The message is safe to show the person. */
public class SessionRejectedException extends RuntimeException {

    public SessionRejectedException(String message) {
        super(message);
    }
}
