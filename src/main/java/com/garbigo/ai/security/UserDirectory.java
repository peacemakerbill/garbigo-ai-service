package com.garbigo.ai.security;

import com.garbigo.ai.config.AiProperties;
import com.garbigo.ai.exception.SessionRejectedException;
import com.garbigo.ai.util.Json;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Asks auth-service who a token belongs to. The token carries no role, so this is also how the role is learned, and
 * because auth-service checks the session and the revocation list, a signed-out or disabled account is refused here
 * too. Answers are kept for a few seconds so a burst of requests costs one call, never longer.
 */
@Component
public class UserDirectory {

    private static final Logger log = LoggerFactory.getLogger(UserDirectory.class);
    private static final long KEEP_MILLIS = 15_000;
    private static final int MAX_ENTRIES = 5_000;

    private record Cached(AuthenticatedUser user, long until) {
    }

    private final RestClient client;
    private final ConcurrentHashMap<String, Cached> cache = new ConcurrentHashMap<>();

    public UserDirectory(AiProperties props) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory();
        factory.setReadTimeout(Duration.ofSeconds(8));
        this.client = RestClient.builder().baseUrl(props.services().authUrl()).requestFactory(factory).build();
    }

    /** Who this token is, or a failure that says why not. */
    public AuthenticatedUser resolve(String token, String expectedUserId) {
        String key = fingerprint(token);
        long now = System.currentTimeMillis();
        Cached hit = cache.get(key);
        if (hit != null && hit.until() > now) {
            return hit.user();
        }
        AuthenticatedUser user = fetch(token, expectedUserId);
        if (cache.size() > MAX_ENTRIES) {
            cache.entrySet().removeIf(e -> e.getValue().until() <= now);
            if (cache.size() > MAX_ENTRIES) {
                cache.clear();
            }
        }
        cache.put(key, new Cached(user, now + KEEP_MILLIS));
        return user;
    }

    /** Drops what is remembered for this token, used when a person signs out. */
    public void forget(String token) {
        cache.remove(fingerprint(token));
    }

    private AuthenticatedUser fetch(String token, String expectedUserId) {
        String body;
        try {
            body = client.get().uri("/users/profile")
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .body(String.class);
        } catch (RestClientResponseException e) {
            HttpStatusCode status = e.getStatusCode();
            if (status.value() == 401 || status.value() == 403) {
                throw new SessionRejectedException("Your session is no longer valid. Please sign in again.");
            }
            log.warn("auth-service answered {} while resolving a user", status.value());
            throw new SessionRejectedException("The account service is not available right now. Please try again.");
        } catch (ResourceAccessException e) {
            log.warn("auth-service could not be reached: {}", e.getClass().getSimpleName());
            throw new SessionRejectedException("The account service is not available right now. Please try again.");
        }

        Map<String, Object> profile = Json.map(body);
        String id = text(profile.get("id"));
        String role = text(profile.get("role"));
        if (id.isEmpty() || role.isEmpty()) {
            throw new SessionRejectedException("Your account could not be identified. Please sign in again.");
        }
        if (expectedUserId != null && !expectedUserId.equals(id)) {
            // The token and the account disagree. Treat it as forged.
            throw new SessionRejectedException("Your session is no longer valid. Please sign in again.");
        }
        if (Boolean.FALSE.equals(profile.get("active")) || Boolean.TRUE.equals(profile.get("archived"))) {
            throw new SessionRejectedException("This account is not active.");
        }

        String first = text(profile.get("firstName"));
        String last = text(profile.get("lastName"));
        String name = (first + " " + last).trim();
        if (name.isEmpty()) {
            name = text(profile.get("username"));
        }
        return new AuthenticatedUser(id, role.toUpperCase(), name, text(profile.get("email")), token);
    }

    private static String text(Object value) {
        return value == null ? "" : value.toString().trim();
    }

    private static String fingerprint(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
