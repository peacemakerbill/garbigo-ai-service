package com.garbigo.ai.settings;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface SettingsRepository extends MongoRepository<SettingsDoc, String> {
}
