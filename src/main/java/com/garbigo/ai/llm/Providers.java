package com.garbigo.ai.llm;

import java.util.List;
import java.util.Locale;

/**
 * The model providers an administrator can switch between. Each one has a fixed address and a default model. The
 * model names are only starting points: providers rename their models often, so an administrator can type any name
 * in the settings, or pick one from the provider's own live list.
 */
public final class Providers {

    public static final String ANTHROPIC = "anthropic";
    public static final String OPENAI = "openai";
    public static final String DEEPSEEK = "deepseek";
    public static final String GROK = "grok";
    public static final String CUSTOM = "custom";

    /** What the settings call "use the provider named in AI_PROVIDER". */
    public static final String AUTO = "auto";

    public record Info(
            String id,
            String label,
            String baseUrl,
            String keyEnv,
            String defaultModel,
            List<String> suggested,
            boolean openAiStyle,
            String note) {
    }

    public static final List<Info> ALL = List.of(
            new Info(ANTHROPIC, "Anthropic Claude", "https://api.anthropic.com", "ANTHROPIC_API_KEY",
                    "claude-sonnet-5-5", List.of("claude-haiku-4-5", "claude-sonnet-5-5", "claude-opus-5-5"), false,
                    "The default. Claude Haiku is the quickest choice."),
            new Info(OPENAI, "OpenAI", "https://api.openai.com/v1", "OPENAI_API_KEY",
                    "gpt-6-luna", List.of("gpt-6-luna", "gpt-6.3-astra"), true,
                    "Prompt caching is automatic."),
            new Info(DEEPSEEK, "DeepSeek", "https://api.deepseek.com", "DEEPSEEK_API_KEY",
                    "deepseek-flash", List.of("deepseek-flash", "deepseek-v4-pro"), true,
                    "Low cost, with automatic caching of repeated prompts."),
            new Info(GROK, "xAI Grok", "https://api.x.ai/v1", "XAI_API_KEY",
                    "grok-4-1-fast-non-reasoning", List.of("grok-4-1-fast-non-reasoning", "grok-4-1-fast-reasoning"), true,
                    "The non reasoning model answers fastest."),
            new Info(CUSTOM, "Custom endpoint", "", "CUSTOM_API_KEY",
                    "", List.of(), true,
                    "Any OpenAI compatible server: Gemini, Groq, OpenRouter, Ollama. Set CUSTOM_BASE_URL."));

    private Providers() {
    }

    public static Info info(String id) {
        for (Info i : ALL) {
            if (i.id().equals(id)) {
                return i;
            }
        }
        return ALL.get(0);
    }

    public static boolean known(String id) {
        return ALL.stream().anyMatch(i -> i.id().equals(id));
    }

    /** Maps the older AI_PROVIDER names to one of ours. Names we do not know are treated as a custom endpoint. */
    public static String family(String envProvider) {
        String p = envProvider == null ? "" : envProvider.trim().toLowerCase(Locale.ROOT);
        return switch (p) {
            case "", "anthropic", "claude" -> ANTHROPIC;
            case "openai" -> OPENAI;
            case "deepseek" -> DEEPSEEK;
            case "grok", "xai" -> GROK;
            default -> CUSTOM;
        };
    }
}
