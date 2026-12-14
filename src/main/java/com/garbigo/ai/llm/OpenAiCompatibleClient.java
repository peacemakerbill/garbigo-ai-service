package com.garbigo.ai.llm;

import com.garbigo.ai.config.AiProperties;
import com.garbigo.ai.exception.LlmException;
import com.garbigo.ai.util.Json;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Talks to any OpenAI compatible chat completions endpoint: OpenAI, Gemini, Groq, OpenRouter, Ollama. Conversations
 * are kept in the Anthropic block format, so this class translates both ways.
 */
public class OpenAiCompatibleClient implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(OpenAiCompatibleClient.class);

    private final AiProperties.Llm config;
    private final RestClient client;

    public OpenAiCompatibleClient(AiProperties.Llm config) {
        this.config = config;
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory();
        factory.setReadTimeout(Duration.ofSeconds(config.timeoutSeconds()));
        String base = config.baseUrl() == null || config.baseUrl().isBlank()
                ? "https://api.openai.com/v1" : AnthropicClient.stripSlash(config.baseUrl());
        this.client = RestClient.builder().baseUrl(base).requestFactory(factory).build();
    }

    @Override
    public String provider() {
        return "openai-compatible";
    }

    @Override
    public String model() {
        return config.model();
    }

    @Override
    public boolean configured() {
        // A local Ollama needs no key, so a custom base URL counts as configured.
        return config.configured() || (config.baseUrl() != null && !config.baseUrl().isBlank());
    }

    @Override
    public LlmResult complete(String system, List<LlmMessage> messages, List<Map<String, Object>> tools) {
        return complete(system, messages, tools, config.maxTokens());
    }

    @Override
    public LlmResult complete(String system, List<LlmMessage> messages, List<Map<String, Object>> tools, int maxTokens) {
        if (!configured()) {
            throw new LlmException("The assistant is not set up yet. Ask an administrator to add the AI key.", 503);
        }
        List<Map<String, Object>> wire = new ArrayList<>();
        wire.add(Map.of("role", "system", "content", system));
        for (LlmMessage m : messages) {
            if ("assistant".equals(m.role())) {
                wire.add(assistantMessage(m));
            } else {
                wire.addAll(userMessages(m));
            }
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", config.model());
        body.put("messages", wire);
        body.put("max_tokens", maxTokens);
        if (config.sendsTemperature()) {
            body.put("temperature", config.temperature());
        }
        if (tools != null && !tools.isEmpty()) {
            List<Map<String, Object>> defs = new ArrayList<>();
            for (Map<String, Object> t : tools) {
                defs.add(Map.of("type", "function", "function", Map.of(
                        "name", t.get("name"),
                        "description", t.get("description"),
                        "parameters", simplify(t.get("input_schema")))));
            }
            body.put("tools", defs);
        }

        String raw;
        try {
            var request = client.post().uri("/chat/completions").contentType(MediaType.APPLICATION_JSON);
            if (config.configured()) {
                request = request.header("Authorization", "Bearer " + config.apiKey());
            }
            raw = request.body(Json.write(body)).retrieve().body(String.class);
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            log.warn("Model endpoint answered {}: {}", status, AnthropicClient.shorten(e.getResponseBodyAsString()));
            throw new LlmException(AnthropicClient.friendly(status), status);
        } catch (ResourceAccessException e) {
            log.warn("Model endpoint could not be reached: {}", e.getClass().getSimpleName());
            throw new LlmException("The assistant could not reach its model. Please try again in a moment.", 503);
        }

        Map<String, Object> answer = Json.map(raw);
        List<Map<String, Object>> content = new ArrayList<>();
        String stop = "end_turn";
        if (answer.get("choices") instanceof List<?> choices && !choices.isEmpty()
                && choices.get(0) instanceof Map<?, ?> choice) {
            Object message = choice.get("message");
            if (message instanceof Map<?, ?> msg) {
                Object text = msg.get("content");
                if (text instanceof String s && !s.isBlank()) {
                    content.add(Map.of("type", "text", "text", s));
                }
                if (msg.get("tool_calls") instanceof List<?> calls) {
                    for (Object c : calls) {
                        if (c instanceof Map<?, ?> call && call.get("function") instanceof Map<?, ?> fn) {
                            Map<String, Object> input = Json.map(String.valueOf(fn.get("arguments")));
                            content.add(Map.of(
                                    "type", "tool_use",
                                    "id", String.valueOf(call.get("id")),
                                    "name", String.valueOf(fn.get("name")),
                                    "input", input));
                        }
                    }
                }
            }
            boolean usedTools = content.stream().anyMatch(b -> "tool_use".equals(b.get("type")));
            String finish = String.valueOf(choice.get("finish_reason"));
            stop = usedTools ? "tool_use" : "length".equals(finish) ? "max_tokens" : "end_turn";
        }
        int in = 0;
        int out = 0;
        if (answer.get("usage") instanceof Map<?, ?> usage) {
            in = AnthropicClient.number(usage.get("prompt_tokens"));
            out = AnthropicClient.number(usage.get("completion_tokens"));
        }
        return new LlmResult(content, stop, in, out);
    }

    /**
     * Some OpenAI compatible servers, Gemini in particular, reject schema keywords they do not know. The checks this
     * service makes itself do not depend on them, so they are removed or softened for the wire only.
     */
    static Object simplify(Object node) {
        if (node instanceof Map<?, ?> m) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : m.entrySet()) {
                String key = String.valueOf(e.getKey());
                if (key.equals("additionalProperties")) {
                    continue;
                }
                if (key.equals("exclusiveMinimum")) {
                    out.put("minimum", e.getValue());
                    continue;
                }
                out.put(key, simplify(e.getValue()));
            }
            return out;
        }
        if (node instanceof List<?> list) {
            List<Object> out = new ArrayList<>();
            for (Object item : list) {
                out.add(simplify(item));
            }
            return out;
        }
        return node;
    }

    private static Map<String, Object> assistantMessage(LlmMessage m) {
        StringBuilder text = new StringBuilder();
        List<Map<String, Object>> calls = new ArrayList<>();
        for (Map<String, Object> block : m.content()) {
            String type = String.valueOf(block.get("type"));
            if ("text".equals(type)) {
                text.append(block.get("text"));
            } else if ("tool_use".equals(type)) {
                calls.add(Map.of(
                        "id", String.valueOf(block.get("id")),
                        "type", "function",
                        "function", Map.of(
                                "name", String.valueOf(block.get("name")),
                                "arguments", Json.write(block.get("input") == null ? Map.of() : block.get("input")))));
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("role", "assistant");
        out.put("content", text.length() == 0 ? "" : text.toString());
        if (!calls.isEmpty()) {
            out.put("tool_calls", calls);
        }
        return out;
    }

    private static List<Map<String, Object>> userMessages(LlmMessage m) {
        List<Map<String, Object>> out = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        for (Map<String, Object> block : m.content()) {
            String type = String.valueOf(block.get("type"));
            if ("tool_result".equals(type)) {
                out.add(Map.of(
                        "role", "tool",
                        "tool_call_id", String.valueOf(block.get("tool_use_id")),
                        "content", String.valueOf(block.get("content"))));
            } else if ("text".equals(type)) {
                text.append(block.get("text"));
            }
        }
        if (text.length() > 0) {
            out.add(Map.of("role", "user", "content", text.toString()));
        }
        return out;
    }
}
