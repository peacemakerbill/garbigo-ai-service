package com.garbigo.ai.service;

import com.garbigo.ai.model.AuditEntry;
import com.garbigo.ai.repository.AuditRepository;
import com.garbigo.ai.security.AuthenticatedUser;
import com.garbigo.ai.util.Json;
import com.garbigo.ai.util.Redactor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;

/** Writes the permanent record. A failure to write never breaks a chat, but is logged loudly. */
@Service
public class AuditService {

    public static final String CHAT = "CHAT";
    public static final String TOOL_READ = "TOOL_READ";
    public static final String ACTION_PROPOSED = "ACTION_PROPOSED";
    public static final String ACTION_CONFIRMED = "ACTION_CONFIRMED";
    public static final String ACTION_CANCELLED = "ACTION_CANCELLED";
    public static final String ACTION_EXECUTED = "ACTION_EXECUTED";
    public static final String ACTION_FAILED = "ACTION_FAILED";
    public static final String DENIED = "DENIED";
    public static final String RATE_LIMITED = "RATE_LIMITED";
    public static final String INJECTION_SUSPECT = "INJECTION_SUSPECT";

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final AuditRepository repository;

    public AuditService(AuditRepository repository) {
        this.repository = repository;
    }

    public void record(AuthenticatedUser user, String conversationId, String event, String tool,
                       Map<String, Object> args, String outcome) {
        try {
            String detail = args == null ? null : Json.write(Redactor.forAudit(args));
            repository.save(new AuditEntry(null, user.id(), user.role(), conversationId, event, tool, detail,
                    outcome, Instant.now()));
        } catch (Exception e) {
            log.error("Could not write audit entry {} for user {}: {}", event, user.id(), e.getMessage());
        }
        log.info("audit event={} user={} role={} tool={} outcome={}", event, user.id(), user.role(), tool, outcome);
    }
}
