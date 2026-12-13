package com.garbigo.ai.tools;

/** What came back from running a tool. text is what the model reads. */
public record ToolOutcome(boolean ok, int status, String text, String screen) {

    public static ToolOutcome success(String text) {
        return new ToolOutcome(true, 200, text, null);
    }

    public static ToolOutcome screen(String key, String text) {
        return new ToolOutcome(true, 200, text, key);
    }

    public static ToolOutcome failure(int status, String text) {
        return new ToolOutcome(false, status, text, null);
    }
}
