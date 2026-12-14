package com.garbigo.ai.document;

import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface DocumentRepository extends MongoRepository<GeneratedDocument, String> {

    Optional<GeneratedDocument> findByIdAndUserId(String id, String userId);

    List<GeneratedDocument> findByUserIdOrderByCreatedAtDesc(String userId, Pageable pageable);

    List<GeneratedDocument> findByUserIdAndConversationIdOrderByCreatedAtAsc(String userId, String conversationId);

    long countByUserIdAndCreatedAtAfter(String userId, Instant after);

    long countByUserId(String userId);

    void deleteByUserIdAndConversationId(String userId, String conversationId);

    void deleteByUserId(String userId);
}
