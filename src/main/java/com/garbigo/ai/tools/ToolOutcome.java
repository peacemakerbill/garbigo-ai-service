package com.garbigo.ai.tools;

import com.garbigo.ai.document.DocInfo;

import java.util.List;

/**
 * What came back from running a tool. text is what the model reads. documents are files the tool made, which the app
 * shows as cards. full is the whole answer of a read tool, for documents that take their rows from it.
 */
public record ToolOutcome(boolean ok, int status, String text, String screen, List<DocInfo> documents, Object full) {

    public ToolOutcome(boolean ok, int status, String text, String screen) {
        this(ok, status, text, screen, List.of(), null);
    }

    public static ToolOutcome success(String text) {
        return new ToolOutcome(true, 200, text, null);
    }

    public static ToolOutcome screen(String key, String text) {
        return new ToolOutcome(true, 200, text, key);
    }

    public static ToolOutcome failure(int status, String text) {
        return new ToolOutcome(false, status, text, null);
    }

    public static ToolOutcome document(String text, DocInfo doc) {
        return new ToolOutcome(true, 200, text, null, List.of(doc), null);
    }

    /** The same outcome, carrying the whole answer for later tools in the turn. */
    public ToolOutcome withFull(Object whole) {
        return new ToolOutcome(ok, status, text, screen, documents, whole);
    }
}
