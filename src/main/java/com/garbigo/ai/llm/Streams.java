package com.garbigo.ai.llm;

import com.garbigo.ai.exception.LlmException;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

/** The small amount of plain HTTP the streaming calls and the model lists need. */
final class Streams {

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    private Streams() {
    }

    static HttpRequest.Builder request(String url, int timeoutSeconds) {
        return HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(Math.max(5, timeoutSeconds)));
    }

    /** Sends the request and returns as soon as the headers are in. The body is read by the caller. */
    static HttpResponse<InputStream> open(HttpRequest request) {
        try {
            return HTTP.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("The assistant was interrupted. Please try again.", 503);
        } catch (IOException | RuntimeException e) {
            throw new LlmException("The assistant could not reach its model. Please try again in a moment.", 503,
                    e.getClass().getSimpleName() + ": " + String.valueOf(e.getMessage()));
        }
    }

    /** Reads what is left of a short body, such as an error message, and closes it. */
    static String drain(InputStream in) {
        try (in) {
            byte[] bytes = in.readNBytes(4000);
            return new String(bytes, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }

    /** A GET that returns the body text, or throws with the provider's own words in the detail. */
    static String get(String url, Map<String, String> headers, int timeoutSeconds) {
        HttpRequest.Builder b = request(url, timeoutSeconds).GET();
        headers.forEach(b::header);
        HttpResponse<InputStream> response = open(b.build());
        String body = drain(response.body());
        int status = response.statusCode();
        if (status / 100 != 2) {
            throw new LlmException(AnthropicClient.friendly(status), status, body);
        }
        return body;
    }

    /** Ids from a model list answer shaped like {"data":[{"id":"..."}]}, sorted and without repeats. */
    static List<String> ids(Map<String, Object> answer) {
        TreeSet<String> out = new TreeSet<>();
        if (answer.get("data") instanceof List<?> list) {
            for (Object o : list) {
                if (o instanceof Map<?, ?> m && m.get("id") instanceof String id && !id.isBlank()) {
                    out.add(id);
                }
            }
        }
        return List.copyOf(out);
    }

    /** Models that cannot write chat answers are left out of the picker. */
    static boolean chatModel(String id) {
        String s = id.toLowerCase(Locale.ROOT);
        for (String bad : new String[]{"embed", "whisper", "tts", "dall-e", "moderation", "transcribe", "image", "audio",
                "realtime", "speech", "rerank", "search-preview"}) {
            if (s.contains(bad)) {
                return false;
            }
        }
        return true;
    }
}
