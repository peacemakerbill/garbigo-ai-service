package com.garbigo.ai.llm;

import com.garbigo.ai.exception.LlmException;
import com.garbigo.ai.util.Json;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.io.InputStream;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Talks to any OpenAI compatible chat completions endpoint: OpenAI, Gemini, Groq, OpenRouter, Ollama. Conversations
 * are kept in the Anthropic block format, so this class translates both ways.
 */
public class OpenAiCompatibleClient implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(OpenAiCompatibleClient.class);

    private final LlmEndpoint config;
    private final String base;
    private final RestClient client;
    /** OpenAI wants max_completion_tokens, the others max_tokens. Corrected for good if a server says otherwise. */
    private volatile String tokenParam;
    private volatile boolean temperatureRejected;
    private volatile boolean usageOptionRejected;

    public OpenAiCompatibleClient(LlmEndpoint config) {
        this.config = config;
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory();
        factory.setReadTimeout(Duration.ofSeconds(config.timeoutSeconds()));
        this.base = config.baseUrl() == null || config.baseUrl().isBlank()
                ? "https://api.openai.com/v1" : AnthropicClient.stripSlash(config.baseUrl());
        this.client = RestClient.builder().baseUrl(base).requestFactory(factory).build();
        this.tokenParam = Providers.OPENAI.equals(config.id()) ? "max_completion_tokens" : "max_tokens";
    }

    @Override
    public String provider() {
        return config.id();
    }

    @Override
    public String model() {
        return config.model();
    }

    @Override
    public boolean configured() {
        // A local Ollama needs no key, so a custom endpoint counts as configured with just its address.
        if (Providers.CUSTOM.equals(config.id())) {
            return config.baseUrl() != null && !config.baseUrl().isBlank();
        }
        return config.hasKey();
    }

    @Override
    public LlmResult complete(String system, List<LlmMessage> messages, List<Map<String, Object>> tools) {
        return complete(system, messages, tools, config.maxTokens());
    }

    private Map<String, Object> body(String system, List<LlmMessage> messages, List<Map<String, Object>> tools, int maxTokens) {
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
        body.put(tokenParam, maxTokens);
        if (config.sendsTemperature() && !temperatureRejected) {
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
        return body;
    }

    private void requireReady() {
        if (!configured()) {
            throw new LlmException("The assistant is not set up yet. Ask an administrator to add the AI key.", 503);
        }
    }

    /**
     * Fixes the request when a server names the field it dislikes. Servers differ here: the newest OpenAI models want
     * max_completion_tokens, some refuse temperature, some do not know stream_options. Learned once, kept for good.
     *
     * @return true when the body was changed and the call is worth repeating
     */
    boolean adjust(Map<String, Object> body, String detail) {
        String text = detail == null ? "" : detail.toLowerCase(java.util.Locale.ROOT);
        if (body.containsKey("temperature") && text.contains("temperature")) {
            temperatureRejected = true;
            body.remove("temperature");
            return true;
        }
        if (body.containsKey("stream_options") && text.contains("stream_options")) {
            usageOptionRejected = true;
            body.remove("stream_options");
            return true;
        }
        boolean refusal = text.contains("unsupported") || text.contains("not supported") || text.contains("unrecognized")
                || text.contains("unknown parameter") || text.contains("unexpected");
        if (body.containsKey("max_tokens") && text.contains("max_tokens") && (refusal || text.contains("max_completion_tokens"))) {
            tokenParam = "max_completion_tokens";
            body.put("max_completion_tokens", body.remove("max_tokens"));
            return true;
        }
        if (body.containsKey("max_completion_tokens") && text.contains("max_completion_tokens") && refusal) {
            tokenParam = "max_tokens";
            body.put("max_tokens", body.remove("max_completion_tokens"));
            return true;
        }
        return false;
    }

    @Override
    public LlmResult complete(String system, List<LlmMessage> messages, List<Map<String, Object>> tools, int maxTokens) {
        requireReady();
        Map<String, Object> body = body(system, messages, tools, maxTokens);
        String raw = post(body, 0);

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

    private String post(Map<String, Object> body, int attempt) {
        try {
            var request = client.post().uri("/chat/completions").contentType(MediaType.APPLICATION_JSON);
            if (config.hasKey()) {
                request = request.header("Authorization", "Bearer " + config.apiKey());
            }
            return request.body(Json.write(body)).retrieve().body(String.class);
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            String detail = e.getResponseBodyAsString();
            if (status == 400 && attempt < 3 && adjust(body, detail)) {
                log.info("Model endpoint {} refused a field, repeating the call without it: {}", config.id(),
                        AnthropicClient.shorten(detail));
                return post(body, attempt + 1);
            }
            log.warn("Model endpoint {} answered {}: {}", config.id(), status, AnthropicClient.shorten(detail));
            throw new LlmException(AnthropicClient.friendly(status), status, detail);
        } catch (ResourceAccessException e) {
            log.warn("Model endpoint {} could not be reached: {}", config.id(), e.getClass().getSimpleName());
            throw new LlmException("The assistant could not reach its model. Please try again in a moment.", 503,
                    e.getClass().getSimpleName());
        }
    }

    @Override
    public LlmResult stream(String system, List<LlmMessage> messages, List<Map<String, Object>> tools, int maxTokens,
                            Consumer<String> onText) {
        requireReady();
        Map<String, Object> body = body(system, messages, tools, maxTokens);
        body.put("stream", true);
        if (!usageOptionRejected) {
            body.put("stream_options", Map.of("include_usage", true));
        }
        for (int attempt = 0; ; attempt++) {
            HttpRequest.Builder request = Streams.request(base + "/chat/completions", config.timeoutSeconds())
                    .header("content-type", "application/json")
                    .header("accept", "text/event-stream");
            if (config.hasKey()) {
                request.header("Authorization", "Bearer " + config.apiKey());
            }
            HttpResponse<InputStream> response = Streams.open(
                    request.POST(HttpRequest.BodyPublishers.ofString(Json.write(body))).build());
            int status = response.statusCode();
            if (status / 100 == 2) {
                OpenAiStream parts = new OpenAiStream(onText);
                boolean stalled;
                try {
                    stalled = SseReader.read(response.body(), config.timeoutSeconds(), parts);
                } catch (java.io.IOException e) {
                    throw new LlmException("The assistant lost its connection to the model. Please try again.", 503, e.getMessage());
                }
                if (stalled || !parts.finished()) {
                    throw new LlmException("The assistant stopped answering. Please try again.", 504);
                }
                return parts.result();
            }
            String detail = Streams.drain(response.body());
            if (status == 400 && attempt < 3 && adjust(body, detail)) {
                log.info("Model endpoint {} refused a field, repeating the call without it: {}", config.id(),
                        AnthropicClient.shorten(detail));
                continue;
            }
            log.warn("Model endpoint {} answered {}: {}", config.id(), status, AnthropicClient.shorten(detail));
            throw new LlmException(AnthropicClient.friendly(status), status, detail);
        }
    }

    @Override
    public List<String> models() {
        Map<String, String> headers = new LinkedHashMap<>();
        if (config.hasKey()) {
            headers.put("Authorization", "Bearer " + config.apiKey());
        }
        List<String> all = Streams.ids(Json.map(Streams.get(base + "/models", headers, config.timeoutSeconds())));
        return all.stream().filter(Streams::chatModel).toList();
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
