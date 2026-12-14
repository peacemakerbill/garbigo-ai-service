package com.garbigo.ai.tools;

import java.util.Map;

/**
 * Where a tool is running: which chat, which message, the person's time zone, and the full answers that read tools gave
 * earlier in the same turn. A document can take its table rows from those answers, so a report of hundreds of rows does
 * not have to be written out by the model.
 */
public record ToolContext(String conversationId, long messageSeq, String timezone, Map<String, Object> results) {

    public static ToolContext none() {
        return new ToolContext(null, 0, null, Map.of());
    }
}
