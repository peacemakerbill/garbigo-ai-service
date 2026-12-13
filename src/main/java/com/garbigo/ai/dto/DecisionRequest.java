package com.garbigo.ai.dto;

/** The person's answer to a waiting change. Payments also need acknowledged set to true. */
public record DecisionRequest(Boolean acknowledged) {

    public boolean isAcknowledged() {
        return Boolean.TRUE.equals(acknowledged);
    }
}
