package com.garbigo.ai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Everything configurable about the assistant. Values come from application.yml, which reads the environment. */
@ConfigurationProperties(prefix = "garbigo.ai")
public record AiProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue Llm llm,
        @DefaultValue Services services,
        @DefaultValue Limits limits,
        @DefaultValue Security security,
        @DefaultValue Console console) {

    public record Llm(
            @DefaultValue("anthropic") String provider,
            @DefaultValue("") String apiKey,
            @DefaultValue("claude-sonnet-5-5") String model,
            @DefaultValue("") String baseUrl,
            @DefaultValue("1800") int maxTokens,
            Double temperature,
            @DefaultValue("60") int timeoutSeconds) {

        public boolean configured() {
            return apiKey != null && !apiKey.isBlank();
        }

        /**
         * Temperature is optional. It is sent only when AI_TEMPERATURE is set, because some models
         * (claude-sonnet-5-5 among them) refuse the field altogether.
         */
        public boolean sendsTemperature() {
            return temperature != null && temperature >= 0 && !temperature.isNaN();
        }
    }

    public record Services(
            @DefaultValue("http://localhost:8080") String authUrl,
            @DefaultValue("http://localhost:8081") String collectionUrl,
            @DefaultValue("http://localhost:8082") String messengerUrl,
            @DefaultValue("http://localhost:8084") String walletUrl,
            @DefaultValue("25") int timeoutSeconds) {
    }

    public record Limits(
            @DefaultValue("12") int messagesPerMinute,
            @DefaultValue("300") int messagesPerDay,
            @DefaultValue("30") int actionsPerHour,
            @DefaultValue("4000") int maxMessageChars,
            @DefaultValue("6") int maxToolRounds,
            @DefaultValue("12000") int maxToolResultChars,
            @DefaultValue("30") int historyMessages,
            @DefaultValue("300") int pendingTtlSeconds) {
    }

    /** The built in test console at /console. Switch it off in production. */
    public record Console(
            @DefaultValue("true") boolean enabled,
            @DefaultValue("http://localhost:* http://127.0.0.1:*") String connectSrc) {
    }

    public record Security(
            @DefaultValue("http://localhost:*,http://127.0.0.1:*") List<String> allowedOrigins,
            @DefaultValue List<String> disabledRoles,
            @DefaultValue List<String> disabledTools,
            @DefaultValue("true") boolean moneyToolsEnabled,
            @DefaultValue("Africa/Nairobi") String defaultTimezone) {

        public Set<String> disabledRoleSet() {
            return normalise(disabledRoles);
        }

        public Set<String> disabledToolSet() {
            return disabledTools.stream().map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toSet());
        }

        private static Set<String> normalise(List<String> values) {
            return values.stream().map(s -> s.trim().toUpperCase(Locale.ROOT)).filter(s -> !s.isEmpty())
                    .collect(Collectors.toSet());
        }
    }
}
