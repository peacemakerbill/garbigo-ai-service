package com.garbigo.ai.controller;

import com.garbigo.ai.exception.ApiException;
import com.garbigo.ai.exception.LlmException;
import com.garbigo.ai.llm.LlmClient;
import com.garbigo.ai.llm.LlmEndpoint;
import com.garbigo.ai.llm.LlmRouter;
import com.garbigo.ai.llm.Providers;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Administrator view of the model providers: which are ready, a one click connection test and the live model list.
 * The choice itself is saved through the ordinary settings (model.provider), so it is audited and cached like any
 * other setting. Keys are never returned, only whether they are present. The rules in SecurityConfig keep everything
 * under /ai/admin to ADMIN.
 */
@RestController
@RequestMapping("/ai/admin/llm")
public class AdminLlmController {

    public record TestRequest(String provider, String model) {
    }

    private final LlmRouter router;

    public AdminLlmController(LlmRouter router) {
        this.router = router;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> overview() {
        String active = router.activeId();
        String fallback = router.fallbackId();
        List<Map<String, Object>> providers = new ArrayList<>();
        for (Providers.Info info : Providers.ALL) {
            LlmEndpoint e = router.endpoint(info.id());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", info.id());
            m.put("label", info.label());
            m.put("configured", router.ready(info.id()));
            m.put("keyEnv", info.keyEnv());
            m.put("baseUrl", e.baseUrl() == null ? "" : e.baseUrl());
            m.put("model", e.model());
            m.put("defaultModel", info.defaultModel());
            m.put("suggested", info.suggested());
            m.put("note", info.note());
            m.put("active", info.id().equals(active));
            m.put("fallback", info.id().equals(fallback));
            providers.add(m);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("active", active);
        out.put("activeModel", router.model());
        out.put("fallback", fallback);
        out.put("providers", providers);
        return noStore(out);
    }

    /** Sends one short message to a provider and reports how long the first words and the whole answer took. */
    @PostMapping("/test")
    public ResponseEntity<Map<String, Object>> test(@RequestBody TestRequest body) {
        String id = body == null || body.provider() == null ? "" : body.provider().strip();
        if (!Providers.known(id)) {
            throw ApiException.badRequest("Choose one of: anthropic, openai, deepseek, grok, custom.");
        }
        String model = body.model() == null ? null : body.model().strip();
        LlmEndpoint endpoint = router.endpoint(id, model);
        LlmClient client = router.clientFor(id, model);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("provider", id);
        out.put("model", endpoint.model());
        if (!client.configured()) {
            out.put("ok", false);
            out.put("message", Providers.CUSTOM.equals(id)
                    ? "No address found. Set CUSTOM_BASE_URL in the environment and restart the service."
                    : "No key found. Set " + Providers.info(id).keyEnv() + " in the environment and restart the service.");
            return noStore(out);
        }
        long started = System.nanoTime();
        AtomicLong first = new AtomicLong(-1);
        try {
            LlmClient.LlmResult result = client.stream("You are a connection check. Answer in one short sentence.",
                    List.of(new LlmClient.LlmMessage("user", List.of(Map.of("type", "text", "text", "Reply with the word ok.")))),
                    List.of(), 256, text -> first.compareAndSet(-1, (System.nanoTime() - started) / 1_000_000));
            long total = (System.nanoTime() - started) / 1_000_000;
            out.put("ok", true);
            out.put("firstWordMs", first.get() < 0 ? total : first.get());
            out.put("totalMs", total);
            out.put("inputTokens", result.inputTokens());
            out.put("outputTokens", result.outputTokens());
            out.put("message", "Connected. First words in " + (first.get() < 0 ? total : first.get()) + " ms, whole answer in " + total + " ms.");
        } catch (LlmException e) {
            out.put("ok", false);
            out.put("status", e.status());
            out.put("message", e.getMessage());
            out.put("detail", redact(e.detail(), endpoint.apiKey()));
        }
        return noStore(out);
    }

    /** The model names the provider offers right now, so the settings can use a name that really exists. */
    @GetMapping("/models")
    public ResponseEntity<Map<String, Object>> models(@RequestParam String provider) {
        if (!Providers.known(provider)) {
            throw ApiException.badRequest("Choose one of: anthropic, openai, deepseek, grok, custom.");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("provider", provider);
        LlmClient client = router.clientFor(provider, null);
        if (!client.configured()) {
            out.put("models", List.of());
            out.put("error", "This provider has no key yet.");
            return noStore(out);
        }
        try {
            out.put("models", client.models());
        } catch (LlmException e) {
            out.put("models", List.of());
            out.put("error", e.getMessage());
            out.put("detail", redact(e.detail(), router.endpoint(provider).apiKey()));
        }
        return noStore(out);
    }

    /** Keeps the key out of anything shown on screen, in case a provider repeats it in an error. */
    static String redact(String text, String key) {
        String t = text == null ? "" : text;
        if (key != null && key.length() >= 8) {
            t = t.replace(key, "[key]");
        }
        return t.length() > 400 ? t.substring(0, 400) : t;
    }

    private static <T> ResponseEntity<T> noStore(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }
}
