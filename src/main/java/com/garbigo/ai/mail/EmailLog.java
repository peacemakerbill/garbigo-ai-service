package com.garbigo.ai.mail;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** A record of every email the assistant sent or tried to send, kept for the administrators and for the daily limit. */
@Document("ai_email_log")
@CompoundIndex(name = "user_time", def = "{'userId': 1, 'at': -1}")
public record EmailLog(
        @Id String id,
        @Indexed String userId,
        String userEmail,
        String role,
        /** Recipient addresses, comma separated. */
        String to,
        String subject,
        String template,
        /** Names of attached files, comma separated. */
        String attachments,
        /** SENT or FAILED. */
        String status,
        String error,
        @Indexed(expireAfter = "180d") Instant at) {

    public EmailLog withId(String newId) {
        return new EmailLog(newId, userId, userEmail, role, to, subject, template, attachments, status, error, at);
    }
}
