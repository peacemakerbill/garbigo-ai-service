package com.garbigo.ai.dto;

import java.util.List;

/** Whether the assistant is ready for this person, and what to offer first. notice says why it is not ready. */
public record StatusResponse(
        boolean enabled,
        boolean ready,
        String role,
        String name,
        int toolCount,
        boolean moneyTools,
        List<String> suggestions,
        String notice,
        String assistantName,
        String greeting,
        boolean documents,
        boolean email) {
}
