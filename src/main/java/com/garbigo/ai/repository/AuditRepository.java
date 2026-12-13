package com.garbigo.ai.repository;

import com.garbigo.ai.model.AuditEntry;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface AuditRepository extends MongoRepository<AuditEntry, String> {

    List<AuditEntry> findByOrderByAtDesc(Pageable pageable);

    List<AuditEntry> findByUserIdOrderByAtDesc(String userId, Pageable pageable);

    List<AuditEntry> findByEventOrderByAtDesc(String event, Pageable pageable);
}
