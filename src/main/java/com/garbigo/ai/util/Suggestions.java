package com.garbigo.ai.util;

import java.util.List;
import java.util.Map;

/** Starter questions shown as chips, so people see what the assistant can do without having to guess. */
public final class Suggestions {

    private static final Map<String, List<String>> BY_ROLE = Map.of(
            "CLIENT", List.of(
                    "Book a pickup for tomorrow morning",
                    "What is my wallet balance?",
                    "Where is my collector?",
                    "Show my pickups this week",
                    "Add 500 shillings with M-Pesa",
                    "Find a top rated collector near me"),
            "COLLECTOR", List.of(
                    "What jobs do I have today?",
                    "Show open pickups near me",
                    "Plan my route for today",
                    "Mark my current job as done",
                    "How much have I earned this week?",
                    "Withdraw my balance to M-Pesa"),
            "ADMIN", List.of(
                    "Give me today's platform overview",
                    "Which collector applications are waiting?",
                    "Show security events from today",
                    "Which pickups have no collector?",
                    "Any complaints still open?",
                    "How are payments doing today?"),
            "OPERATIONS", List.of(
                    "What is happening live right now?",
                    "Show pickups with no collector",
                    "Assign a collector to a waiting pickup",
                    "How are collectors performing this month?",
                    "Show septic requests that are urgent",
                    "Any complaints about missed pickups?"),
            "FINANCE", List.of(
                    "Give me today's money report",
                    "Which deposits are waiting for a decision?",
                    "Show withdrawals waiting for approval",
                    "What do the payment gateways hold?",
                    "Find a wallet by email",
                    "Show failed payments this week"),
            "SUPPORT", List.of(
                    "Show open complaints",
                    "Look up a customer for me",
                    "Where is this pickup right now?",
                    "Which applications need more information?",
                    "Show billing complaints",
                    "Help me reply to a customer"));

    private Suggestions() {
    }

    public static List<String> forRole(String role) {
        return BY_ROLE.getOrDefault(role, List.of("What can you do for me?"));
    }
}
