package com.garbigo.ai.dto;

import com.garbigo.ai.document.DocInfo;

import java.util.List;

/** What a chat turn or a decision on an action gives back to the app. */
public record ChatResult(
        String conversationId,
        String title,
        String reply,
        PendingView pending,
        List<Step> steps,
        List<String> screens,
        ActionResult action,
        List<DocInfo> documents) {

    /** A tool the assistant used on the way, shown as a small chip in the app. */
    public record Step(String tool, String label, boolean ok) {
    }

    /** What happened to an action the person just confirmed. */
    public record ActionResult(String actionId, String tool, boolean ok, String status) {
    }

    /** A change waiting for the person's yes. */
    public record PendingView(
            String id,
            String tool,
            String risk,
            String summary,
            List<Detail> details,
            boolean requiresAcknowledgement,
            String expiresAt) {
    }

    public record Detail(String label, String value) {
    }
}
