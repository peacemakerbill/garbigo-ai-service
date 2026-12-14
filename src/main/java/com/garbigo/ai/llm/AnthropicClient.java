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

/** Talks to the Anthropic Messages API with tool use. */
public class AnthropicClient implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(AnthropicClient.class);

    private final AiProperties.Llm config;
    private final RestClient client;
    /** Set once the API refuses the temperature field, so later calls stop sending it. */
    private volatile boolean temperatureRejected;

    public AnthropicClient(AiProperties.Llm config) {
        this.config = config;
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory();
        factory.setReadTimeout(Duration.ofSeconds(config.timeoutSeconds()));
        String base = config.baseUrl() == null || config.baseUrl().isBlank()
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
        return config.configured();
    }

    @Override
    public LlmResult complete(String system, List<LlmMessage> messages, List<Map<String, Object>> tools) {
        return complete(system, messages, tools, config.maxTokens());
    }

    @Override
    @SuppressWarnings("unchecked")
    public LlmResult complete(String system, List<LlmMessage> messages, List<Map<String, Object>> tools, int maxTokens) {
        if (!configured()) {
            throw new LlmException("The assistant is not set up yet. Ask an administrator to add the AI key.", 503);
        }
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
            throw new LlmException(friendly(status), status);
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
