package com.garbigo.ai.dto;

import java.util.List;
import java.util.Map;

/** A whole chat to show again, with the change that still waits for a yes, if there is one. */
public record ConversationDetail(String id, String title, List<Map<String, Object>> messages,
                                 ChatResult.PendingView pending, List<com.garbigo.ai.document.DocInfo> documents) {
}
