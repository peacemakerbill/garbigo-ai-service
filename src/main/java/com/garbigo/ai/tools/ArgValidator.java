package com.garbigo.ai.tools;

import com.garbigo.ai.exception.InvalidArgumentsException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Checks what the model asked for against the tool's schema before anything is sent anywhere. The model is treated as
 * an untrusted caller: unknown fields, wrong types, oversized values and odd characters in identifiers are all refused.
 */
public final class ArgValidator {

    /** Identifiers that end up inside a URL path. Letters, digits and a few safe marks only. */
    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9_.:@-]{1,128}");
    private static final int MAX_TEXT = 2000;
    private static final int MAX_ITEMS = 50;
    private static final int MAX_DEPTH = 3;
    /** Free form content, such as the blocks of a document, may be larger and deeper, but is still bounded. */
    private static final int FREE_DEPTH = 8;
    private static final int FREE_TEXT = 6000;
    private static final int FREE_LIST = 6000;
    private static final int FREE_NODES = 300_000;

    private ArgValidator() {
    }

    /** Returns a cleaned copy of the arguments, or throws Invalid with a message the model can act on. */
    public static Map<String, Object> validate(ToolSpec tool, Map<String, Object> args, Set<String> pathArgs) {
        Map<String, Object> input = args == null ? Map.of() : args;
        return object(tool.schema(), input, "", pathArgs, 0);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> object(Map<String, Object> schema, Map<String, Object> input, String where,
                                              Set<String> pathArgs, int depth) {
        if (depth > MAX_DEPTH) {
            throw new InvalidArgumentsException("Too deeply nested at " + where);
        }
        Map<String, Object> props = (Map<String, Object>) schema.getOrDefault("properties", Map.of());
        Map<String, Object> clean = new LinkedHashMap<>();

        for (String key : input.keySet()) {
            if (!props.containsKey(key)) {
                throw new InvalidArgumentsException("Unknown field \"" + where + key + "\". Allowed: " + String.join(", ", props.keySet()));
            }
        }
        if (schema.get("required") instanceof List<?> required) {
            for (Object r : required) {
                Object v = input.get(String.valueOf(r));
                if (v == null || (v instanceof String s && s.isBlank())) {
                    throw new InvalidArgumentsException("Missing required field \"" + where + r + "\". Ask the person for it.");
                }
            }
        }
        for (Map.Entry<String, Object> e : input.entrySet()) {
            if (e.getValue() == null) {
                continue;
            }
            Map<String, Object> prop = (Map<String, Object>) props.get(e.getKey());
            clean.put(e.getKey(), value(prop, e.getValue(), where + e.getKey(), pathArgs.contains(e.getKey()), depth));
        }
        return clean;
    }

    @SuppressWarnings("unchecked")
    private static Object value(Map<String, Object> prop, Object v, String name, boolean isPathPart, int depth) {
        String type = String.valueOf(prop.get("type"));
        switch (type) {
            case "string" -> {
                if (!(v instanceof String s)) {
                    throw new InvalidArgumentsException("\"" + name + "\" must be text.");
                }
                String text = s.strip();
                if (text.length() > MAX_TEXT) {
                    throw new InvalidArgumentsException("\"" + name + "\" is too long.");
                }
                if (isPathPart && !SAFE_ID.matcher(text).matches()) {
                    throw new InvalidArgumentsException("\"" + name + "\" is not a valid identifier. Look it up with a search tool first.");
                }
                if (prop.get("enum") instanceof List<?> allowed && !allowed.contains(text)) {
                    throw new InvalidArgumentsException("\"" + name + "\" must be one of: " + allowed);
                }
                if (text.chars().anyMatch(c -> c < 32 && c != '\n' && c != '\t')) {
                    throw new InvalidArgumentsException("\"" + name + "\" has characters that are not allowed.");
                }
                return text;
            }
            case "number", "integer" -> {
                if (!(v instanceof Number n)) {
                    throw new InvalidArgumentsException("\"" + name + "\" must be a number.");
                }
                double d = n.doubleValue();
                if (Double.isNaN(d) || Double.isInfinite(d)) {
                    throw new InvalidArgumentsException("\"" + name + "\" is not a valid number.");
                }
                if ("integer".equals(type) && d != Math.rint(d)) {
                    throw new InvalidArgumentsException("\"" + name + "\" must be a whole number.");
                }
                if (prop.get("exclusiveMinimum") instanceof Number min && d <= min.doubleValue()) {
                    throw new InvalidArgumentsException("\"" + name + "\" must be above " + min + ".");
                }
                if (prop.get("minimum") instanceof Number min && d < min.doubleValue()) {
                    throw new InvalidArgumentsException("\"" + name + "\" must be at least " + min + ".");
                }
                if (prop.get("maximum") instanceof Number max && d > max.doubleValue()) {
                    throw new InvalidArgumentsException("\"" + name + "\" must be at most " + max + ".");
                }
                return "integer".equals(type) ? (Object) Long.valueOf(n.longValue()) : n;
            }
            case "boolean" -> {
                if (!(v instanceof Boolean)) {
                    throw new InvalidArgumentsException("\"" + name + "\" must be true or false.");
                }
                return v;
            }
            case "array" -> {
                if (!(v instanceof List<?> list)) {
                    throw new InvalidArgumentsException("\"" + name + "\" must be a list.");
                }
                int cap = prop.get("maxItems") instanceof Number n ? Math.min(n.intValue(), 300) : MAX_ITEMS;
                if (list.size() > cap) {
                    throw new InvalidArgumentsException("\"" + name + "\" has too many items. The most allowed is " + cap + ".");
                }
                Map<String, Object> items = (Map<String, Object>) prop.getOrDefault("items", Map.of("type", "string"));
                return list.stream().map(item -> value(items, item, name + "[]", false, depth + 1)).toList();
            }
            case "object" -> {
                if (!(v instanceof Map<?, ?> m)) {
                    throw new InvalidArgumentsException("\"" + name + "\" must be an object.");
                }
                if (Boolean.TRUE.equals(prop.get("additionalProperties"))) {
                    return free(m, name, 0, new int[]{FREE_NODES});
                }
                return object(prop, (Map<String, Object>) m, name + ".", Set.of(), depth + 1);
            }
            default -> throw new InvalidArgumentsException("\"" + name + "\" has an unsupported type.");
        }
    }

    /** Cleans content the model composed freely: plain values only, bounded in size and depth. */
    private static Object free(Object v, String name, int depth, int[] budget) {
        if (depth > FREE_DEPTH || budget[0]-- <= 0) {
            throw new InvalidArgumentsException("\"" + name + "\" is too large or too deeply nested. Make it smaller.");
        }
        if (v == null || v instanceof Boolean) {
            return v;
        }
        if (v instanceof Number n) {
            double d = n.doubleValue();
            if (Double.isNaN(d) || Double.isInfinite(d)) {
                throw new InvalidArgumentsException("\"" + name + "\" has a number that is not valid.");
            }
            return n;
        }
        if (v instanceof String s) {
            String text = s.length() > FREE_TEXT ? s.substring(0, FREE_TEXT) : s;
            StringBuilder sb = new StringBuilder(text.length());
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (c >= 32 || c == '\n' || c == '\t') {
                    sb.append(c);
                }
            }
            return sb.toString();
        }
        if (v instanceof List<?> list) {
            if (list.size() > FREE_LIST) {
                throw new InvalidArgumentsException("\"" + name + "\" has too many items. The most allowed is " + FREE_LIST + ".");
            }
            List<Object> out = new java.util.ArrayList<>(list.size());
            for (Object item : list) {
                out.add(free(item, name, depth + 1, budget));
            }
            return out;
        }
        if (v instanceof Map<?, ?> m) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : m.entrySet()) {
                String key = String.valueOf(e.getKey());
                if (key.length() > 60) {
                    throw new InvalidArgumentsException("\"" + name + "\" has a field name that is too long.");
                }
                out.put(key, free(e.getValue(), name + "." + key, depth + 1, budget));
            }
            return out;
        }
        throw new InvalidArgumentsException("\"" + name + "\" has a value of an unsupported type.");
    }
}
