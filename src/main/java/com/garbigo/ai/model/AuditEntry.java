package com.garbigo.ai.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** A line in the permanent record of what the assistant did and what people allowed it to do. Kept for a year. */
@Document("ai_audit")
public record AuditEntry(
        @Id String id,
        @Indexed String userId,
        String role,
        String conversationId,
        @Indexed String event,
        String tool,
        String detail,
        String outcome,
        @Indexed(expireAfter = "365d") Instant at) {

    /** Lets Spring Data hand back the saved copy with its new id, since a record cannot be changed in place. */
    public AuditEntry withId(String newId) {
        return new AuditEntry(newId, userId, role, conversationId, event, tool, detail, outcome, at);
    }
}
