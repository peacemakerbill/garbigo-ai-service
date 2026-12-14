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

/** Talks to the Anthropic Messages API with tool use. */
public class AnthropicClient implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(AnthropicClient.class);

    private final LlmEndpoint config;
    private final String base;
    private final RestClient client;
    /** Set once the API refuses the temperature field, so later calls stop sending it. */
    private volatile boolean temperatureRejected;

    public AnthropicClient(LlmEndpoint config) {
        this.config = config;
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory();
        factory.setReadTimeout(Duration.ofSeconds(config.timeoutSeconds()));
        this.base = config.baseUrl() == null || config.baseUrl().isBlank()
                ? "https://api.anthropic.com" : stripSlash(config.baseUrl());
        this.client = RestClient.builder().baseUrl(base).requestFactory(factory).build();
    }

    @Override
    public String provider() {
        return "anthropic";
    }

    @Override
    public String model() {
        return config.model();
    }

    @Override
    public boolean configured() {
        return config.hasKey();
    }

    @Override
    public LlmResult complete(String system, List<LlmMessage> messages, List<Map<String, Object>> tools) {
        return complete(system, messages, tools, config.maxTokens());
    }

    private Map<String, Object> body(String system, List<LlmMessage> messages, List<Map<String, Object>> tools, int maxTokens) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", config.model());
        body.put("max_tokens", maxTokens);
        if (config.sendsTemperature() && !temperatureRejected) {
            body.put("temperature", config.temperature());
        }
        body.put("system", List.of(Map.of(
                "type", "text", "text", system, "cache_control", Map.of("type", "ephemeral"))));

        List<Map<String, Object>> wire = new ArrayList<>();
        for (LlmMessage m : messages) {
            wire.add(Map.of("role", m.role(), "content", m.content()));
        }
        body.put("messages", wire);

        if (tools != null && !tools.isEmpty()) {
            List<Map<String, Object>> withCache = new ArrayList<>(tools);
            Map<String, Object> last = new LinkedHashMap<>(withCache.get(withCache.size() - 1));
            last.put("cache_control", Map.of("type", "ephemeral"));
            withCache.set(withCache.size() - 1, last);
            body.put("tools", withCache);
        }
        return body;
    }

    private void requireKey() {
        if (!configured()) {
            throw new LlmException("The assistant is not set up yet. Ask an administrator to add the AI key.", 503);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public LlmResult complete(String system, List<LlmMessage> messages, List<Map<String, Object>> tools, int maxTokens) {
        requireKey();
        Map<String, Object> body = body(system, messages, tools, maxTokens);

        String raw = send(body);

        Map<String, Object> answer = Json.map(raw);
        List<Map<String, Object>> content = new ArrayList<>();
        if (answer.get("content") instanceof List<?> blocks) {
            for (Object b : blocks) {
                if (b instanceof Map<?, ?> block) {
                    content.add((Map<String, Object>) block);
                }
            }
        }
        String stop = String.valueOf(answer.getOrDefault("stop_reason", "end_turn"));
        int in = 0;
        int out = 0;
        if (answer.get("usage") instanceof Map<?, ?> usage) {
            in = number(usage.get("input_tokens")) + number(usage.get("cache_read_input_tokens"))
                    + number(usage.get("cache_creation_input_tokens"));
            out = number(usage.get("output_tokens"));
        }
        return new LlmResult(content, stop, in, out);
    }

    @Override
    public LlmResult stream(String system, List<LlmMessage> messages, List<Map<String, Object>> tools, int maxTokens,
                            Consumer<String> onText) {
        requireKey();
        Map<String, Object> body = body(system, messages, tools, maxTokens);
        body.put("stream", true);
        HttpRequest request = Streams.request(base + "/v1/messages", config.timeoutSeconds())
                .header("x-api-key", config.apiKey())
                .header("anthropic-version", "2023-06-01")
                .header("content-type", "application/json")
                .header("accept", "text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(Json.write(body)))
                .build();
        HttpResponse<InputStream> response = Streams.open(request);
        int status = response.statusCode();
        if (status / 100 != 2) {
            String detail = Streams.drain(response.body());
            if (status == 400 && body.containsKey("temperature") && mentionsTemperature(detail)) {
                temperatureRejected = true;
                log.warn("Model {} does not accept temperature. Retrying without it.", config.model());
                return stream(system, messages, tools, maxTokens, onText);
            }
            log.warn("Anthropic answered {}: {}", status, shorten(detail));
            throw new LlmException(friendly(status), status, detail);
        }
        AnthropicStream parts = new AnthropicStream(onText);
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

    @Override
    public List<String> models() {
        String raw = Streams.get(base + "/v1/models?limit=100",
                Map.of("x-api-key", config.apiKey() == null ? "" : config.apiKey(), "anthropic-version", "2023-06-01"),
                config.timeoutSeconds());
        return Streams.ids(Json.map(raw));
    }

    /** Posts the request. If the API refuses the temperature field it is dropped and the call is repeated once. */
    private String send(Map<String, Object> body) {
        try {
            return client.post().uri("/v1/messages")
                    .header("x-api-key", config.apiKey())
                    .header("anthropic-version", "2023-06-01")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Json.write(body))
                    .retrieve()
                    .body(String.class);
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            String detail = e.getResponseBodyAsString();
            if (status == 400 && body.containsKey("temperature") && mentionsTemperature(detail)) {
                temperatureRejected = true;
                body.remove("temperature");
                log.warn("Model {} does not accept temperature. Retrying without it. Leave AI_TEMPERATURE empty to stop sending it.",
                        config.model());
                return send(body);
            }
            log.warn("Anthropic answered {}: {}", status, shorten(detail));
            throw new LlmException(friendly(status), status, detail);
        } catch (ResourceAccessException e) {
            log.warn("Anthropic could not be reached: {}", e.getClass().getSimpleName());
            throw new LlmException("The assistant could not reach its model. Please try again in a moment.", 503);
        }
    }

    static boolean mentionsTemperature(String text) {
        return text != null && text.toLowerCase(java.util.Locale.ROOT).contains("temperature");
    }

    static String friendly(int status) {
        return switch (status) {
            case 401, 403 -> "The assistant's AI key was refused. Ask an administrator to check it.";
            case 429, 529 -> "The assistant is very busy right now. Please try again in a moment.";
            case 400 -> "The assistant could not process that. Try rephrasing, or start a new chat.";
            default -> "The assistant had a problem reaching its model. Please try again.";
        };
    }

    static int number(Object value) {
        return value instanceof Number n ? n.intValue() : 0;
    }

    static String shorten(String text) {
        if (text == null) {
            return "";
        }
        return text.length() > 300 ? text.substring(0, 300) : text;
    }

    static String stripSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
