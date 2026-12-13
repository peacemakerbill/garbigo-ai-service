package com.garbigo.ai.enums;

/** Where a change the assistant prepared stands. It is stored by name. */
public enum ActionStatus {
    /** Waiting for the person's yes. */
    PENDING,
    /** The person said yes and the change is running. Only one request can ever take it to this state. */
    EXECUTING,
    DONE,
    FAILED,
    CANCELLED,
    EXPIRED
}
