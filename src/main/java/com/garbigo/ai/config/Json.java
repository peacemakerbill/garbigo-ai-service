package com.garbigo.ai.config;

import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One shared JSON helper so every class reads and writes JSON the same way. Maps and lists only, no tree types. */
public final class Json {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private Json() {
    }

    public static String write(Object value) {
        return MAPPER.writeValueAsString(value);
    }

    /** Parses any JSON text into Maps, Lists, Strings, Numbers, Booleans or null. Returns null when it is not JSON. */
    public static Object parse(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            String trimmed = text.trim();
            if (trimmed.startsWith("{")) {
                return MAPPER.readValue(trimmed, Map.class);
            }
            if (trimmed.startsWith("[")) {
                return MAPPER.readValue(trimmed, List.class);
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> map(String text) {
        Object parsed = parse(text);
        return parsed instanceof Map<?, ?> m ? (Map<String, Object>) m : new LinkedHashMap<>();
    }

    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> blocks(String text) {
        Object parsed = parse(text);
        if (parsed instanceof List<?> list) {
            List<Map<String, Object>> out = new ArrayList<>();
            for (Object o : list) {
                if (o instanceof Map<?, ?> m) {
                    out.add((Map<String, Object>) m);
                }
            }
            return out;
        }
        return new ArrayList<>();
    }
}
