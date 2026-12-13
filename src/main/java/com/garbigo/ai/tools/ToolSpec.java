package com.garbigo.ai.tools;

import com.garbigo.ai.enums.Risk;
import com.garbigo.ai.enums.Target;

import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * One thing the assistant can do. Each tool is a fixed call to one Garbigo endpoint, so the model can only pick from
 * this list and can never invent a URL, a header or a service. The person's own token is used for every call, which
 * means Garbigo's normal permissions apply to the assistant exactly as they apply to the person.
 */
public record ToolSpec(
        String name,
        String description,
        Set<String> roles,
        Risk risk,
        Target target,
        String method,
        String path,
        Map<String, Object> schema,
        Set<String> queryParams,
        Function<Map<String, Object>, Map<String, Object>> bodyShaper,
        Function<Map<String, Object>, String> summarizer) {

    /** The definition handed to the model. */
    public Map<String, Object> forModel() {
        return Map.of("name", name, "description", description, "input_schema", schema);
    }

    public boolean allowedFor(String role) {
        return roles.contains(role);
    }

    /** A plain sentence for the confirmation card, written by this service from the real arguments. */
    public String summarize(Map<String, Object> args) {
        if (summarizer != null) {
            return summarizer.apply(args);
        }
        return "Run \"" + name.replace('_', ' ') + "\"";
    }
}
