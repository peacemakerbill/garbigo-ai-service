package com.garbigo.ai.security;

/**
 * The person on the other end of a request. The token is kept only so the assistant can speak to the other Garbigo
 * services as this person. It is never logged, never sent to the model and never stored.
 */
public record AuthenticatedUser(String id, String role, String name, String email, String token) {

    @Override
    public String toString() {
        return "AuthenticatedUser[id=" + id + ", role=" + role + "]";
    }
}
