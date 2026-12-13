package com.garbigo.ai.tools;

/** Which Garbigo service a tool talks to. INTERNAL tools never leave this service. */
public enum Target {
    AUTH,
    COLLECTION,
    MESSENGER,
    WALLET,
    INTERNAL
}
