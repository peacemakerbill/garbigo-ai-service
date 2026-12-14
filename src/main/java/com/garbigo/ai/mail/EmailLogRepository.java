package com.garbigo.ai.mail;

import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;

public interface EmailLogRepository extends MongoRepository<EmailLog, String> {

    long countByUserIdAndStatusAndAtAfter(String userId, String status, Instant after);

    List<EmailLog> findByOrderByAtDesc(Pageable pageable);

    List<EmailLog> findByUserIdOrderByAtDesc(String userId, Pageable pageable);
}
