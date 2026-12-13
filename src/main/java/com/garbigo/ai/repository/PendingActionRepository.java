package com.garbigo.ai.repository;

import com.garbigo.ai.model.PendingAction;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface PendingActionRepository extends MongoRepository<PendingAction, String> {

    Optional<PendingAction> findByIdAndUserId(String id, String userId);

    List<PendingAction> findByConversationIdAndUserIdAndStatus(String conversationId, String userId, String status);
}
