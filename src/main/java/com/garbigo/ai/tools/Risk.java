package com.garbigo.ai.tools;

/**
 * How careful the assistant must be before running a tool.
 * READ runs at once. SAFE_WRITE changes something harmless and easy to undo, such as opening a chat, and runs at once.
 * WRITE changes real data and always waits for the person's confirmation. MONEY moves money and needs the
 * confirmation plus an extra acknowledgement.
 */
public enum Risk {
    READ,
    SAFE_WRITE,
    WRITE,
    MONEY;

    public boolean needsConfirmation() {
        return this == WRITE || this == MONEY;
    }
}
