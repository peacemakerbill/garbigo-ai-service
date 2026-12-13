package com.garbigo.ai.repository;

import com.garbigo.ai.model.StoredMessage;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface MessageRepository extends MongoRepository<StoredMessage, String> {

    List<StoredMessage> findByConversationIdAndUserIdOrderBySeqAsc(String conversationId, String userId);

    List<StoredMessage> findByConversationIdAndUserIdOrderBySeqDesc(String conversationId, String userId,
                                                                    Pageable pageable);

    void deleteByConversationId(String conversationId);
}
