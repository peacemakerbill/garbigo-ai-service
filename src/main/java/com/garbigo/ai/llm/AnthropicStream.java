package com.garbigo.ai.llm;

import com.garbigo.ai.exception.LlmException;
import com.garbigo.ai.util.Json;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

/** Builds a finished answer out of the events of a streamed Anthropic reply, passing the words on as they arrive. */
final class AnthropicStream implements SseReader.Handler {

    private static final class Block {
        String type;
        final StringBuilder text = new StringBuilder();
        String id;
        String name;
        final StringBuilder json = new StringBuilder();
    }

    private final Consumer<String> onText;
    private final TreeMap<Integer, Block> blocks = new TreeMap<>();
    private String stop = "end_turn";
    private int in;
    private int out;
    private boolean finished;

    AnthropicStream(Consumer<String> onText) {
        this.onText = onText;
    }

    boolean finished() {
        return finished;
    }

    @Override
    public void event(String name, String data) {
        Map<String, Object> e = Json.map(data);
        String type = name != null ? name : String.valueOf(e.get("type"));
        switch (type) {
            case "message_start" -> {
                if (e.get("message") instanceof Map<?, ?> m && m.get("usage") instanceof Map<?, ?> u) {
                    in = AnthropicClient.number(u.get("input_tokens")) + AnthropicClient.number(u.get("cache_read_input_tokens"))
                            + AnthropicClient.number(u.get("cache_creation_input_tokens"));
                    out = AnthropicClient.number(u.get("output_tokens"));
                }
            }
            case "content_block_start" -> {
                Block b = new Block();
                if (e.get("content_block") instanceof Map<?, ?> cb) {
                    b.type = String.valueOf(cb.get("type"));
                    if ("tool_use".equals(b.type)) {
                        b.id = String.valueOf(cb.get("id"));
                        b.name = String.valueOf(cb.get("name"));
                    } else if ("text".equals(b.type) && cb.get("text") instanceof String s && !s.isEmpty()) {
                        b.text.append(s);
                        onText.accept(s);
                    }
                }
                blocks.put(AnthropicClient.number(e.get("index")), b);
            }
            case "content_block_delta" -> {
                Block b = blocks.get(AnthropicClient.number(e.get("index")));
                if (b != null && e.get("delta") instanceof Map<?, ?> d) {
                    String dt = String.valueOf(d.get("type"));
                    if ("text_delta".equals(dt) && d.get("text") instanceof String s) {
                        b.text.append(s);
                        onText.accept(s);
                    } else if ("input_json_delta".equals(dt) && d.get("partial_json") instanceof String s) {
                        b.json.append(s);
                    }
                }
            }
            case "message_delta" -> {
                if (e.get("delta") instanceof Map<?, ?> d && d.get("stop_reason") != null) {
                    stop = String.valueOf(d.get("stop_reason"));
                }
                if (e.get("usage") instanceof Map<?, ?> u) {
                    int o = AnthropicClient.number(u.get("output_tokens"));
                    if (o > 0) {
                        out = o;
                    }
                }
            }
            case "message_stop" -> finished = true;
            case "error" -> {
                String kind = "";
                String message = "";
                if (e.get("error") instanceof Map<?, ?> err) {
                    kind = String.valueOf(err.get("type"));
                    message = String.valueOf(err.get("message"));
                }
                int status = kind.contains("overloaded") ? 529 : kind.contains("rate_limit") ? 429 : 502;
                throw new LlmException(AnthropicClient.friendly(status), status, message);
            }
            default -> {
                // ping and anything new are ignored
            }
        }
    }

    LlmClient.LlmResult result() {
        List<Map<String, Object>> content = new ArrayList<>();
        for (Block b : blocks.values()) {
            if ("text".equals(b.type) && b.text.length() > 0) {
                content.add(Map.of("type", "text", "text", b.text.toString()));
            } else if ("tool_use".equals(b.type)) {
                Map<String, Object> use = new LinkedHashMap<>();
                use.put("type", "tool_use");
                use.put("id", b.id);
                use.put("name", b.name);
                use.put("input", b.json.length() == 0 ? new LinkedHashMap<String, Object>() : Json.map(b.json.toString()));
                content.add(use);
            }
        }
        return new LlmClient.LlmResult(content, stop, in, out);
    }
}
