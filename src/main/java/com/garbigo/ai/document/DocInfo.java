package com.garbigo.ai.document;

import java.util.List;
import java.util.Map;

/** What the app is told about a document: enough to draw its card and offer its downloads. */
public record DocInfo(
        String id,
        String title,
        String fileName,
        int pages,
        int rows,
        String theme,
        Map<String, Object> design,
        List<Format> formats,
        long messageSeq,
        String conversationId,
        String createdAt,
        String expiresAt) {

    /** A file type the document can be downloaded as. */
    public record Format(String ext, String label, String mime) {
    }
}
