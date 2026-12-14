package com.garbigo.ai.service;

import com.garbigo.ai.dto.ChatResult;

/**
 * Lets the caller watch a chat turn while it happens: the words as they are written, and the tools as they run. The
 * streaming endpoints turn these into server sent events. Plain calls pass NONE and nothing is reported.
 */
public interface ChatEvents {

    ChatEvents NONE = new ChatEvents() {
    };

    /** True when the caller wants the words as they are written. */
    default boolean streams() {
        return false;
    }

    /** More words of the answer. */
    default void delta(String text) {
    }

    /** The words so far belonged to a step that is now followed by tool calls, the next words start afresh. */
    default void reset() {
    }

    /** A tool is about to run. */
    default void tool(String name, String label) {
    }

    /** A tool finished. */
    default void step(ChatResult.Step step) {
    }
}
