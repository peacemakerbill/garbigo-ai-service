package com.garbigo.ai.controller;

import com.garbigo.ai.model.AuditEntry;
import com.garbigo.ai.repository.AuditRepository;
import com.garbigo.ai.security.AuthenticatedUser;
import com.garbigo.ai.tools.ToolRegistry;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** For administrators only (the security rules in SecurityConfig enforce it): what the assistant has been doing. */
@RestController
@RequestMapping("/ai/admin")
public class AdminAiController {

    private final AuditRepository audit;
    private final ToolRegistry registry;

    public AdminAiController(AuditRepository audit, ToolRegistry registry) {
        this.audit = audit;
        this.registry = registry;
    }

    @GetMapping("/audit")
    public ResponseEntity<List<AuditEntry>> audit(@RequestParam(required = false) String event,
                                                  @RequestParam(required = false) String userId,
                                                  @RequestParam(defaultValue = "100") int limit) {
        PageRequest page = PageRequest.of(0, Math.max(1, Math.min(limit, 500)));
        List<AuditEntry> rows;
        if (userId != null && !userId.isBlank()) {
            rows = audit.findByUserIdOrderByAtDesc(userId, page);
        } else if (event != null && !event.isBlank()) {
            rows = audit.findByEventOrderByAtDesc(event, page);
        } else {
            rows = audit.findByOrderByAtDesc(page);
        }
        return ResponseEntity.ok(rows);
    }

    @GetMapping("/summary")
    public ResponseEntity<Map<String, Object>> summary(@AuthenticationPrincipal AuthenticatedUser admin) {
        Map<String, Object> out = new LinkedHashMap<>();
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String event : List.of("CHAT", "TOOL_READ", "ACTION_PROPOSED", "ACTION_CONFIRMED", "ACTION_EXECUTED",
                "ACTION_FAILED", "ACTION_CANCELLED", "DENIED", "RATE_LIMITED", "INJECTION_SUSPECT")) {
            counts.put(event, (long) audit.findByEventOrderByAtDesc(event, PageRequest.of(0, 500)).size());
        }
        out.put("recentEventCounts", counts);
        out.put("toolsLoaded", registry.forRole("ADMIN").size());
        return ResponseEntity.ok(out);
    }
}
