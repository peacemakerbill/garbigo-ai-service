package com.garbigo.ai.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * One turn in a chat. contentJson holds the Anthropic style blocks as JSON text, so the model's own tool names and
 * arguments can never trip over MongoDB's key rules.
 */
@Document("ai_messages")
@CompoundIndex(name = "conversation_seq", def = "{'conversationId': 1, 'seq': 1}")
public record StoredMessage(
        @Id String id,
        String conversationId,
        String userId,
        long seq,
        String role,
        String contentJson,
        @Indexed(expireAfter = "90d") Instant createdAt) {

    /** Lets Spring Data hand back the saved copy with its new id, since a record cannot be changed in place. */
    public StoredMessage withId(String newId) {
        return new StoredMessage(newId, conversationId, userId, seq, role, contentJson, createdAt);
    }
}
