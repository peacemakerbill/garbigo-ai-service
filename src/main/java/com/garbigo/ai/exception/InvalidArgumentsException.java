package com.garbigo.ai.exception;

/** The arguments the model sent do not fit the tool. The message tells the model what to fix. */
public class InvalidArgumentsException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InvalidArgumentsException(String message) {
        super(message);
    }
}
