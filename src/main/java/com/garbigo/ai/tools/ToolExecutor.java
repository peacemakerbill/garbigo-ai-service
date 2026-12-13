package com.garbigo.ai.tools;

import com.garbigo.ai.audit.Redactor;
import com.garbigo.ai.config.AiProperties;
import com.garbigo.ai.config.Json;
import com.garbigo.ai.security.AuthenticatedUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Runs a tool by calling the right Garbigo service as the signed in person. The assistant holds no keys of its own:
 * the person's token goes out, so each service decides what that person may do, exactly as it does for the app.
 */
@Component
public class ToolExecutor {

    private static final Logger log = LoggerFactory.getLogger(ToolExecutor.class);
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\w+)}");
    private static final int MAX_LIST_ITEMS = 40;

    private final AiProperties props;
    private final RestClient client;

    public ToolExecutor(AiProperties props) {
        this.props = props;
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory();
        factory.setReadTimeout(Duration.ofSeconds(props.services().timeoutSeconds()));
        this.client = RestClient.builder().requestFactory(factory).build();
    }

    /** The names inside {braces} in a tool's path, which are filled from arguments. */
    public static java.util.Set<String> pathArgs(ToolSpec tool) {
        java.util.Set<String> names = new java.util.LinkedHashSet<>();
        Matcher m = PLACEHOLDER.matcher(tool.path());
        while (m.find()) {
            names.add(m.group(1));
        }
        return names;
    }

    public ToolOutcome run(ToolSpec tool, Map<String, Object> args, AuthenticatedUser user) {
        if (tool.target() == Target.INTERNAL) {
            return internal(tool, args);
        }
        String base = baseUrl(tool.target());
        java.util.Set<String> pathNames = pathArgs(tool);

        Map<String, Object> pathValues = new LinkedHashMap<>();
        Map<String, Object> queryValues = new LinkedHashMap<>();
        Map<String, Object> bodyValues = new LinkedHashMap<>();
        boolean carriesBody = !tool.method().equals("GET") && !tool.method().equals("DELETE");
        for (Map.Entry<String, Object> e : args.entrySet()) {
            if (pathNames.contains(e.getKey())) {
                pathValues.put(e.getKey(), e.getValue());
            } else if (tool.queryParams().contains(e.getKey()) || !carriesBody) {
                queryValues.put(e.getKey(), e.getValue());
            } else {
                bodyValues.put(e.getKey(), e.getValue());
            }
        }

        // Query values go in as template variables, so a value that contains braces can never be read as part of the URL.
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(base + tool.path());
        Map<String, Object> variables = new LinkedHashMap<>(pathValues);
        int n = 0;
        for (Map.Entry<String, Object> e : queryValues.entrySet()) {
            List<?> values = e.getValue() instanceof List<?> list ? list : List.of(e.getValue());
            for (Object item : values) {
                String var = "q" + n++;
                builder.queryParam(e.getKey(), "{" + var + "}");
                variables.put(var, String.valueOf(item));
            }
        }
        URI uri = builder.encode().buildAndExpand(variables).toUri();

        Map<String, Object> body = tool.bodyShaper() != null ? tool.bodyShaper().apply(bodyValues) : bodyValues;

        try {
            var request = client.method(HttpMethod.valueOf(tool.method())).uri(uri)
                    .header("Authorization", "Bearer " + user.token())
                    .header("Accept", MediaType.APPLICATION_JSON_VALUE)
                    .header("X-Garbigo-Client", "garbigo-ai");
            ResponseEntity<String> response;
            if (carriesBody) {
                response = request.contentType(MediaType.APPLICATION_JSON).body(Json.write(body))
                        .retrieve().toEntity(String.class);
            } else {
                response = request.retrieve().toEntity(String.class);
            }
            return ToolOutcome.success(shape(response.getBody()));
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            log.info("tool={} user={} answered {}", tool.name(), user.id(), status);
            return ToolOutcome.failure(status, explain(status, e.getResponseBodyAsString()));
        } catch (ResourceAccessException e) {
            log.warn("tool={} could not reach {}: {}", tool.name(), tool.target(), e.getClass().getSimpleName());
            return ToolOutcome.failure(503, "The " + tool.target().name().toLowerCase()
                    + " service is not reachable right now. Tell the person to try again shortly.");
        }
    }

    private ToolOutcome internal(ToolSpec tool, Map<String, Object> args) {
        if (tool.name().equals("open_screen")) {
            String screen = String.valueOf(args.get("screen"));
            return ToolOutcome.screen(screen, "Opened the " + screen + " screen for the person.");
        }
        return ToolOutcome.failure(501, "That tool is not available.");
    }

    private String baseUrl(Target target) {
        AiProperties.Services s = props.services();
        String url = switch (target) {
            case AUTH -> s.authUrl();
            case COLLECTION -> s.collectionUrl();
            case MESSENGER -> s.messengerUrl();
            case WALLET -> s.walletUrl();
            case INTERNAL -> "";
        };
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    /**
     * Turns a response into text for the model: secrets removed, long lists cut, size capped. Anything that looks like
     * a command inside the data is still just data, and the system prompt says so.
     */
    String shape(String raw) {
        if (raw == null || raw.isBlank()) {
            return "{\"result\":\"done\"}";
        }
        Object parsed = Json.parse(raw);
        String text = parsed == null ? raw : Json.write(trim(parsed, 0));
        int max = props.limits().maxToolResultChars();
        if (text.length() > max) {
            return text.substring(0, max) + "\n[The rest was cut because it was too long. Ask the person to narrow the request.]";
        }
        return text;
    }

    @SuppressWarnings("unchecked")
    private Object trim(Object node, int depth) {
        if (depth > 8) {
            return "[too deep]";
        }
        if (node instanceof Map<?, ?> m) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : m.entrySet()) {
                String key = String.valueOf(e.getKey());
                if (Redactor.isSecretKey(key)) {
                    continue;
                }
                out.put(key, trim(e.getValue(), depth + 1));
            }
            return out;
        }
        if (node instanceof List<?> list) {
            List<Object> out = new ArrayList<>();
            int count = 0;
            for (Object item : list) {
                if (count++ >= MAX_LIST_ITEMS) {
                    out.add("[" + (list.size() - MAX_LIST_ITEMS) + " more not shown]");
                    break;
                }
                out.add(trim(item, depth + 1));
            }
            return out;
        }
        if (node instanceof String s && s.length() > 600) {
            return s.substring(0, 600) + "...";
        }
        return node;
    }

    private String explain(int status, String body) {
        String detail = "";
        Map<String, Object> parsed = Json.map(body);
        for (String key : new String[]{"message", "error", "detail"}) {
            Object v = parsed.get(key);
            if (v instanceof String s && !s.isBlank()) {
                detail = s.length() > 300 ? s.substring(0, 300) : s;
                break;
            }
        }
        String lead = switch (status) {
            case 400, 422 -> "Rejected as invalid";
            case 401 -> "The session is no longer valid. Ask the person to sign in again";
            case 403 -> "Not allowed for this person's role or account";
            case 404 -> "Not found";
            case 409 -> "Conflicts with the current state";
            case 429 -> "Too many requests, try again shortly";
            default -> status >= 500 ? "The service had an error" : "Request failed";
        };
        return detail.isEmpty() ? lead + " (" + status + ")." : lead + " (" + status + "): " + detail;
    }
}
