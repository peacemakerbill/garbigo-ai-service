package com.garbigo.ai.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** One chat thread. Each belongs to exactly one person and is never visible to anyone else. Idle chats expire after 90 days. */
@Document("ai_conversations")
public record Conversation(
        @Id String id,
        @Indexed String userId,
        String title,
        String role,
        Instant createdAt,
        @Indexed(expireAfter = "90d") Instant updatedAt) {

    public Conversation withTitle(String newTitle, Instant now) {
        return new Conversation(id, userId, newTitle, role, createdAt, now);
    }

    /** Lets Spring Data hand back the saved copy with its new id, since a record cannot be changed in place. */
    public Conversation withId(String newId) {
        return new Conversation(newId, userId, title, role, createdAt, updatedAt);
    }
}
