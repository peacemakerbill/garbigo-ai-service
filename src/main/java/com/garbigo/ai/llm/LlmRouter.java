package com.garbigo.ai.llm;

import com.garbigo.ai.config.AiProperties;
import com.garbigo.ai.exception.LlmException;
import com.garbigo.ai.settings.SettingsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * The one LlmClient the rest of the service sees. For every call it looks at the administrator's settings, picks the
 * provider they chose and, if that provider is down or refuses, tries the fallback they named. Keys come from the
 * environment, the choice of provider and model comes from the settings, so switching needs no redeploy.
 */
public class LlmRouter implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(LlmRouter.class);

    private final AiProperties props;
    private final SettingsService settings;
    private final ConcurrentHashMap<String, Cached> clients = new ConcurrentHashMap<>();

    private record Cached(String fingerprint, LlmClient client) {
    }

    public LlmRouter(AiProperties props, SettingsService settings) {
        this.props = props;
        this.settings = settings;
    }

    // what the settings say

    /** The provider in use right now. */
    public String activeId() {
        String chosen = settings.text("model.provider");
        if (chosen.isBlank() || Providers.AUTO.equals(chosen) || !Providers.known(chosen)) {
            return Providers.family(props.llm().provider());
        }
        return chosen;
    }

    /** The provider to fall back on, or null. */
    public String fallbackId() {
        String chosen = settings.text("model.fallbackProvider");
        if (chosen.isBlank() || "none".equals(chosen) || !Providers.known(chosen) || chosen.equals(activeId())) {
            return null;
        }
        return chosen;
    }

    /** The address, key and model for one provider, from the environment and the settings. */
    public LlmEndpoint endpoint(String id) {
        return endpoint(id, null);
    }

    public LlmEndpoint endpoint(String id, String modelOverride) {
        Providers.Info info = Providers.info(id);
        AiProperties.Llm llm = props.llm();
        AiProperties.Providers keys = props.providers();
        boolean env = Providers.family(llm.provider()).equals(id);

        String key = switch (id) {
            case Providers.OPENAI -> keys.openaiKey();
            case Providers.DEEPSEEK -> keys.deepseekKey();
            case Providers.GROK -> keys.grokKey();
            case Providers.CUSTOM -> keys.customKey();
            default -> keys.anthropicKey();
        };
        if ((key == null || key.isBlank()) && env) {
            key = llm.apiKey();
            // AI_API_KEY falls back to ANTHROPIC_API_KEY. That Claude key must never be sent to another company.
            if (!Providers.ANTHROPIC.equals(id) && key != null && !key.isBlank() && key.equals(keys.anthropicKey())) {
                key = "";
            }
        }

        String url;
        if (Providers.CUSTOM.equals(id)) {
            url = keys.customBaseUrl() != null && !keys.customBaseUrl().isBlank() ? keys.customBaseUrl()
                    : env && llm.baseUrl() != null ? llm.baseUrl() : "";
        } else {
            url = env && llm.baseUrl() != null && !llm.baseUrl().isBlank() ? llm.baseUrl() : info.baseUrl();
        }

        String model = modelOverride == null ? "" : modelOverride.strip();
        if (model.isEmpty()) {
            model = settings.text(modelKey(id)).strip();
        }
        // AI_MODEL still sets the model of the provider named in AI_PROVIDER. Its built in default is a Claude name,
        // which means nothing to the other providers, so that one is ignored for them.
        if (model.isEmpty() && env && llm.model() != null && !llm.model().isBlank()
                && (Providers.ANTHROPIC.equals(id) || !llm.model().startsWith("claude"))) {
            model = llm.model();
        }
        if (model.isEmpty()) {
            model = info.defaultModel();
        }
        return new LlmEndpoint(id, info.label(), url, key == null ? "" : key.strip(), model, llm.maxTokens(),
                llm.temperature(), llm.timeoutSeconds());
    }

    public static String modelKey(String id) {
        return "model." + id + "Model";
    }

    /** Whether the environment holds what this provider needs. */
    public boolean ready(String id) {
        return client(endpoint(id)).configured();
    }

    public LlmClient clientFor(String id, String modelOverride) {
        return client(endpoint(id, modelOverride));
    }

    private LlmClient client(LlmEndpoint e) {
        String slot = e.id() + "|" + e.model();
        Cached cached = clients.get(slot);
        if (cached != null && cached.fingerprint().equals(e.fingerprint())) {
            return cached.client();
        }
        LlmClient made = Providers.info(e.id()).openAiStyle() ? new OpenAiCompatibleClient(e) : new AnthropicClient(e);
        if (clients.size() > 40) {
            clients.clear();
        }
        clients.put(slot, new Cached(e.fingerprint(), made));
        return made;
    }

    private LlmClient active() {
        return client(endpoint(activeId()));
    }

    private LlmClient fallback() {
        String id = fallbackId();
        if (id == null) {
            return null;
        }
        LlmClient c = client(endpoint(id));
        return c.configured() ? c : null;
    }

    // LlmClient

    @Override
    public String provider() {
        return activeId();
    }

    @Override
    public String model() {
        return endpoint(activeId()).model();
    }

    @Override
    public boolean configured() {
        return active().configured() || fallback() != null;
    }

    @Override
    public List<String> models() {
        return active().models();
    }

    @Override
    public LlmResult complete(String system, List<LlmMessage> messages, List<Map<String, Object>> tools) {
        return complete(system, messages, tools, endpoint(activeId()).maxTokens());
    }

    @Override
    public LlmResult complete(String system, List<LlmMessage> messages, List<Map<String, Object>> tools, int maxTokens) {
        LlmClient first = active();
        LlmClient second = fallback();
        if (!first.configured() && second != null) {
            return second.complete(system, messages, tools, maxTokens);
        }
        try {
            return first.complete(system, messages, tools, maxTokens);
        } catch (LlmException e) {
            if (second != null && worthRetryingElsewhere(e)) {
                log.warn("{} failed with {}. Trying {}.", first.provider(), e.status(), second.provider());
                return second.complete(system, messages, tools, maxTokens);
            }
            throw e;
        }
    }

    @Override
    public LlmResult stream(String system, List<LlmMessage> messages, List<Map<String, Object>> tools, int maxTokens,
                            Consumer<String> onText) {
        LlmClient first = active();
        LlmClient second = fallback();
        if (!first.configured() && second != null) {
            return second.stream(system, messages, tools, maxTokens, onText);
        }
        AtomicBoolean spoke = new AtomicBoolean();
        Consumer<String> watch = text -> {
            spoke.set(true);
            onText.accept(text);
        };
        try {
            return first.stream(system, messages, tools, maxTokens, watch);
        } catch (LlmException e) {
            // Once words have reached the person it is too late to switch, they would see two answers mixed.
            if (second != null && !spoke.get() && worthRetryingElsewhere(e)) {
                log.warn("{} failed with {}. Trying {}.", first.provider(), e.status(), second.provider());
                return second.stream(system, messages, tools, maxTokens, onText);
            }
            throw e;
        }
    }

    /** A busy or broken provider, a refused key or a model name it does not know. A bad request would fail anywhere. */
    static boolean worthRetryingElsewhere(LlmException e) {
        int s = e.status();
        return s == 401 || s == 402 || s == 403 || s == 404 || s == 408 || s == 429 || s >= 500;
    }
}
