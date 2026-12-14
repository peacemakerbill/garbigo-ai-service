package com.garbigo.ai.settings;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Saved settings. The id is "admin" for the company wide settings and "user:" plus the person's id for personal ones.
 * The values are kept as JSON text so a setting can be added later without touching the database.
 */
@Document("ai_settings")
public record SettingsDoc(@Id String id, String json, Instant updatedAt, String updatedBy) {

    public SettingsDoc withId(String newId) {
        return new SettingsDoc(newId, json, updatedAt, updatedBy);
    }
}
