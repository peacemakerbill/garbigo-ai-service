package com.garbigo.ai.document;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * A document the assistant made. What is saved is the content and the design, not a file: any format is drawn from it
 * when it is downloaded, and a new design can be applied later without writing the content again. It belongs to one
 * person, is deleted after the retention period, and is never visible to anyone else.
 */
@Document("ai_documents")
@CompoundIndex(name = "user_created", def = "{'userId': 1, 'createdAt': -1}")
public record GeneratedDocument(
        @Id String id,
        @Indexed String userId,
        String conversationId,
        /** The number of the message the assistant was writing when it made the document, to show it in place. */
        long messageSeq,
        String title,
        String fileName,
        String specJson,
        String theme,
        /** The changes made to the theme (accent, font and so on) as JSON text. */
        String designJson,
        String brand,
        String footer,
        int pages,
        int rows,
        Instant createdAt,
        Instant updatedAt,
        @Indexed(expireAfter = "0s") Instant expiresAt) {

    public GeneratedDocument withId(String newId) {
        return new GeneratedDocument(newId, userId, conversationId, messageSeq, title, fileName, specJson, theme,
                designJson, brand, footer, pages, rows, createdAt, updatedAt, expiresAt);
    }
}
