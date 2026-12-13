package com.garbigo.ai.enums;

/** Which Garbigo service a tool talks to. INTERNAL tools never leave this service. */
public enum Target {
    AUTH,
    COLLECTION,
    MESSENGER,
    WALLET,
    INTERNAL
}
