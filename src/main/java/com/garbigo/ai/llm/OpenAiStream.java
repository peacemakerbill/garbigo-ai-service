package com.garbigo.ai.llm;

import com.garbigo.ai.exception.LlmException;
import com.garbigo.ai.util.Json;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

/** Builds a finished answer out of the chunks of a streamed OpenAI style reply, passing the words on as they arrive. */
final class OpenAiStream implements SseReader.Handler {

    private static final class Call {
        String id;
        String name = "";
        final StringBuilder args = new StringBuilder();
    }

    private final Consumer<String> onText;
    private final StringBuilder text = new StringBuilder();
    private final TreeMap<Integer, Call> calls = new TreeMap<>();
    private String finish = "";
    private int in;
    private int out;
    private boolean finished;
    private int last = -1;

    OpenAiStream(Consumer<String> onText) {
        this.onText = onText;
    }

    @Override
    public void event(String name, String data) {
        if ("[DONE]".equals(data.strip())) {
            finished = true;
            return;
        }
        Map<String, Object> chunk = Json.map(data);
        if (chunk.get("error") instanceof Map<?, ?> err) {
            Object code = err.get("code");
            int status = code instanceof Number n && n.intValue() >= 400 ? n.intValue() : 502;
            throw new LlmException(AnthropicClient.friendly(status), status, String.valueOf(err.get("message")));
        }
        if (chunk.get("usage") instanceof Map<?, ?> usage) {
            in = AnthropicClient.number(usage.get("prompt_tokens"));
            out = AnthropicClient.number(usage.get("completion_tokens"));
        }
        if (!(chunk.get("choices") instanceof List<?> choices) || choices.isEmpty()
                || !(choices.get(0) instanceof Map<?, ?> choice)) {
            return;
        }
        if (choice.get("delta") instanceof Map<?, ?> delta) {
            if (delta.get("content") instanceof String s && !s.isEmpty()) {
                text.append(s);
                onText.accept(s);
            }
            if (delta.get("tool_calls") instanceof List<?> parts) {
                for (Object p : parts) {
                    if (p instanceof Map<?, ?> part) {
                        take(part);
                    }
                }
            }
        }
        if (choice.get("finish_reason") instanceof String f && !f.isBlank()) {
            finish = f;
        }
    }

    private void take(Map<?, ?> part) {
        Object idx = part.get("index");
        boolean hasId = part.get("id") instanceof String s && !s.isBlank();
        int index;
        boolean named = part.get("function") instanceof Map<?, ?> f && f.get("name") instanceof String nm && !nm.isEmpty();
        if (idx instanceof Number n) {
            index = n.intValue();
        } else if (hasId || last < 0 || (named && !calls.get(last).name.isEmpty())) {
            // No index to go by: a new id, or a new name after a finished call, starts the next call.
            index = last + 1;
        } else {
            index = last;
        }
        last = index;
        Call call = calls.computeIfAbsent(index, k -> new Call());
        if (hasId) {
            call.id = String.valueOf(part.get("id"));
        }
        if (part.get("function") instanceof Map<?, ?> fn) {
            if (fn.get("name") instanceof String n && !n.isEmpty()) {
                call.name = call.name.isEmpty() ? n : n.equals(call.name) ? call.name : call.name + n;
            }
            if (fn.get("arguments") instanceof String a) {
                call.args.append(a);
            }
        }
    }

    boolean finished() {
        return finished || !finish.isEmpty();
    }

    LlmClient.LlmResult result() {
        List<Map<String, Object>> content = new ArrayList<>();
        if (text.length() > 0) {
            content.add(Map.of("type", "text", "text", text.toString()));
        }
        int n = 0;
        for (Call c : calls.values()) {
            if (c.name.isEmpty()) {
                continue;
            }
            n++;
            Map<String, Object> use = new LinkedHashMap<>();
            use.put("type", "tool_use");
            use.put("id", c.id == null || c.id.isBlank() ? "call_" + n + "_" + Integer.toHexString(c.name.hashCode()) : c.id);
            use.put("name", c.name);
            use.put("input", c.args.length() == 0 ? new LinkedHashMap<String, Object>() : Json.map(c.args.toString()));
            content.add(use);
        }
        boolean usedTools = content.stream().anyMatch(b -> "tool_use".equals(b.get("type")));
        String stop = usedTools ? "tool_use" : "length".equals(finish) ? "max_tokens" : "end_turn";
        return new LlmClient.LlmResult(content, stop, in, out);
    }
}
