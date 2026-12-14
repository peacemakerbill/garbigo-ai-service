package com.garbigo.ai.llm;

/**
 * Everything one client needs to talk to one model: where, with which key, and which model. The key comes from the
 * environment only. It is never stored in the database and never sent to the app.
 */
public record LlmEndpoint(
        String id,
        String label,
        String baseUrl,
        String apiKey,
        String model,
        int maxTokens,
        Double temperature,
        int timeoutSeconds) {

    public boolean hasKey() {
        return apiKey != null && !apiKey.isBlank();
    }

    /** Temperature is optional, because some models refuse the field altogether. */
    public boolean sendsTemperature() {
        return temperature != null && temperature >= 0 && !temperature.isNaN();
    }

    /** Used to notice that a cached client is out of date after a setting or a key changed. */
    String fingerprint() {
        return id + "|" + baseUrl + "|" + model + "|" + (apiKey == null ? 0 : apiKey.hashCode()) + "|" + maxTokens + "|" + temperature;
    }
}
