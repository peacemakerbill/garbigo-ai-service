package com.garbigo.ai.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Something the assistant wants to do that needs a person's yes first. The arguments are kept here on the server and
 * are executed exactly as stored, so neither the browser nor the model can change them after the person has seen them.
 */
@Document("ai_pending_actions")
public record PendingAction(
        @Id String id,
        @Indexed String userId,
        String conversationId,
        String toolUseId,
        String tool,
        String risk,
        String argsJson,
        String summary,
        /** Results of read tools the model called in the same turn, as JSON text of tool_result blocks. */
        String siblingResultsJson,
        String status,
        Instant createdAt,
        Instant expiresAt,
        @Indexed(expireAfter = "7d") Instant touchedAt) {

    public static final String PENDING = "PENDING";
    public static final String EXECUTING = "EXECUTING";
    public static final String DONE = "DONE";
    public static final String FAILED = "FAILED";
    public static final String CANCELLED = "CANCELLED";
    public static final String EXPIRED = "EXPIRED";

    /** Lets Spring Data hand back the saved copy with its new id, since a record cannot be changed in place. */
    public PendingAction withId(String newId) {
        return new PendingAction(newId, userId, conversationId, toolUseId, tool, risk, argsJson, summary, siblingResultsJson, status, createdAt, expiresAt, touchedAt);
    }
}
