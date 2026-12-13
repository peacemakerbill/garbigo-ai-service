package com.garbigo.ai.dto;

/** One thing the assistant may do for the person, and how careful it is about it. */
public record ToolInfo(String name, String description, String risk, boolean needsConfirmation) {
}
