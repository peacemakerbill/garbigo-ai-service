package com.garbigo.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** One message from the person. Leave conversationId empty to start a new chat. */
public record ChatRequest(String conversationId, @NotBlank @Size(max = 8000) String message) {
}
