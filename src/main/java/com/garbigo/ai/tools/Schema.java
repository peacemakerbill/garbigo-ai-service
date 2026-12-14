package com.garbigo.ai.tools;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A tiny builder for the JSON schema of a tool's arguments. */
public final class Schema {

    private final Map<String, Object> properties = new LinkedHashMap<>();
    private final List<String> required = new ArrayList<>();

    private Schema() {
    }

    public static Schema obj() {
        return new Schema();
    }

    public Schema str(String name, String description, boolean req) {
        return add(name, req, prop("string", description));
    }

    public Schema str(String name, String description, boolean req, String... allowed) {
        Map<String, Object> p = prop("string", description);
        p.put("enum", List.of(allowed));
        return add(name, req, p);
    }

    public Schema num(String name, String description, boolean req) {
        return add(name, req, prop("number", description));
    }

    /** A number that must be above zero, used for money. */
    public Schema positive(String name, String description, boolean req) {
        Map<String, Object> p = prop("number", description);
        p.put("exclusiveMinimum", 0);
        return add(name, req, p);
    }

    public Schema integer(String name, String description, boolean req) {
        return add(name, req, prop("integer", description));
    }

    public Schema integer(String name, String description, boolean req, int min, int max) {
        Map<String, Object> p = prop("integer", description);
        p.put("minimum", min);
        p.put("maximum", max);
        return add(name, req, p);
    }

    public Schema bool(String name, String description, boolean req) {
        return add(name, req, prop("boolean", description));
    }

    public Schema strings(String name, String description, boolean req, String... allowed) {
        Map<String, Object> p = prop("array", description);
        Map<String, Object> items = new LinkedHashMap<>();
        items.put("type", "string");
        if (allowed.length > 0) {
            items.put("enum", List.of(allowed));
        }
        p.put("items", items);
        return add(name, req, p);
    }

    /** A list of free form objects, for content the model composes itself, such as the blocks of a document. */
    public Schema freeList(String name, String description, boolean req, int maxItems) {
        Map<String, Object> p = prop("array", description);
        Map<String, Object> items = new LinkedHashMap<>();
        items.put("type", "object");
        items.put("additionalProperties", true);
        p.put("items", items);
        p.put("maxItems", maxItems);
        return add(name, req, p);
    }

    /** One free form object, for example a design with a few optional fields. */
    public Schema freeObject(String name, String description, boolean req) {
        Map<String, Object> p = prop("object", description);
        p.put("additionalProperties", true);
        return add(name, req, p);
    }

    public Schema object(String name, String description, boolean req, Schema nested) {
        Map<String, Object> p = nested.build();
        p.put("description", description);
        return add(name, req, p);
    }

    public Map<String, Object> build() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("type", "object");
        out.put("properties", new LinkedHashMap<>(properties));
        if (!required.isEmpty()) {
            out.put("required", new ArrayList<>(required));
        }
        out.put("additionalProperties", false);
        return out;
    }

    private Schema add(String name, boolean req, Map<String, Object> property) {
        properties.put(name, property);
        if (req) {
            required.add(name);
        }
        return this;
    }

    private static Map<String, Object> prop(String type, String description) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("type", type);
        p.put("description", description);
        return p;
    }
}
