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
        @DefaultValue Providers providers,
        @DefaultValue Services services,
        @DefaultValue Limits limits,
        @DefaultValue Security security,
        @DefaultValue Console console,
        @DefaultValue Mail mail) {

    public record Llm(
            @DefaultValue("anthropic") String provider,
            @DefaultValue("") String apiKey,
            @DefaultValue("claude-sonnet-5-5") String model,
            @DefaultValue("") String baseUrl,
            @DefaultValue("3000") int maxTokens,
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

    /**
     * Keys and addresses for the providers an administrator can switch between. The keys live in the environment
     * only. The settings screen shows which ones are present, never their values.
     */
    public record Providers(
            @DefaultValue("") String anthropicKey,
            @DefaultValue("") String openaiKey,
            @DefaultValue("") String deepseekKey,
            @DefaultValue("") String grokKey,
            @DefaultValue("") String customBaseUrl,
            @DefaultValue("") String customKey) {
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

    /**
     * Where email goes out. These are the same variables auth-service reads, with the same names, so one set of values
     * works for both. The password may have quotes or spaces in it, see MailCredentials.
     */
    public record Mail(
            @DefaultValue("smtp.gmail.com") String host,
            @DefaultValue("587") int port,
            @DefaultValue("") String username,
            @DefaultValue("") String password,
            @DefaultValue("garbigo-ai") String heloName,
            @DefaultValue("") String from) {

        public boolean configured() {
            return host != null && !host.isBlank()
                    && !com.garbigo.ai.mail.MailCredentials.cleanUsername(username).isEmpty()
                    && !com.garbigo.ai.mail.MailCredentials.passwordCandidates(password, host).isEmpty();
        }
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
