package com.garbigo.ai.llm;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** One model provider. Messages and answers use the Anthropic block format, adapters translate for other providers. */
public interface LlmClient {

    /** Short name shown on the status endpoint. */
    String provider();

    String model();

    boolean configured();

    /**
     * @param system   the system prompt
     * @param messages the conversation so far, oldest first
     * @param tools    tool definitions with name, description and input_schema
     */
    LlmResult complete(String system, List<LlmMessage> messages, List<Map<String, Object>> tools);

    /** The same, with the longest answer chosen for this call. Providers that cannot do that use their own setting. */
    default LlmResult complete(String system, List<LlmMessage> messages, List<Map<String, Object>> tools, int maxTokens) {
        return complete(system, messages, tools);
    }

    /**
     * The same again, but the words are passed to onText as the model writes them, so the person sees the answer
     * grow instead of waiting for all of it. The returned result is the same as complete would give. Clients that
     * cannot stream answer in one piece.
     */
    default LlmResult stream(String system, List<LlmMessage> messages, List<Map<String, Object>> tools, int maxTokens,
                             Consumer<String> onText) {
        LlmResult result = complete(system, messages, tools, maxTokens);
        for (Map<String, Object> block : result.content()) {
            if ("text".equals(block.get("type")) && block.get("text") instanceof String s && !s.isEmpty()) {
                onText.accept(s);
            }
        }
        return result;
    }

    /** The model names this provider offers right now. Empty when the provider cannot list them. */
    default List<String> models() {
        return List.of();
    }

    /** A conversation turn. role is user or assistant. content holds text, tool_use or tool_result blocks. */
    record LlmMessage(String role, List<Map<String, Object>> content) {
    }

    /** What the model said. stopReason is end_turn, tool_use or max_tokens. */
    record LlmResult(List<Map<String, Object>> content, String stopReason, int inputTokens, int outputTokens) {
    }
}
