package com.garbigo.ai.settings;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One setting: what it is called, how it is checked and how the app should draw it. The apps build their settings
 * screens from this list, so adding a setting here is all it takes to make it appear.
 *
 * <p>type is one of bool, int, text, longtext, enum, list, color or tools. A list with options is a set of choices,
 * a list without options is free text items, and tools is a list of tool names the app offers from the tool list.
 */
public record SettingField(
        String key,
        String group,
        String label,
        String help,
        String type,
        Object def,
        int min,
        int max,
        List<String> options,
        boolean fromEnvironment) {

    static SettingField bool(String key, String group, String label, String help, boolean def) {
        return new SettingField(key, group, label, help, "bool", def, 0, 0, List.of(), false);
    }

    static SettingField integer(String key, String group, String label, String help, int def, int min, int max) {
        return new SettingField(key, group, label, help, "int", def, min, max, List.of(), false);
    }

    /** A number whose starting value comes from the environment, so an administrator only overrides it on purpose. */
    static SettingField baseline(String key, String group, String label, String help, int min, int max) {
        return new SettingField(key, group, label, help, "int", null, min, max, List.of(), true);
    }

    static SettingField text(String key, String group, String label, String help, String def, int maxLen) {
        return new SettingField(key, group, label, help, maxLen > 300 ? "longtext" : "text", def, 0, maxLen, List.of(), false);
    }

    static SettingField choice(String key, String group, String label, String help, String def, List<String> options) {
        return new SettingField(key, group, label, help, "enum", def, 0, 0, options, false);
    }

    static SettingField list(String key, String group, String label, String help, List<String> def, List<String> options) {
        return new SettingField(key, group, label, help, "list", def, 0, 0, options, false);
    }

    static SettingField tools(String key, String group, String label, String help) {
        return new SettingField(key, group, label, help, "tools", List.of(), 0, 0, List.of(), false);
    }

    static SettingField color(String key, String group, String label, String help) {
        return new SettingField(key, group, label, help, "color", "", 0, 0, List.of(), false);
    }

    /** What the app receives. */
    public Map<String, Object> describe() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key);
        m.put("group", group);
        m.put("label", label);
        m.put("help", help);
        m.put("type", type);
        if (type.equals("int")) {
            m.put("min", min);
            m.put("max", max);
        }
        if (type.equals("text") || type.equals("longtext")) {
            m.put("maxLength", max);
        }
        if (def != null) {
            m.put("default", def);
        }
        if (fromEnvironment) {
            m.put("fromEnvironment", true);
        }
        if (!options.isEmpty()) {
            m.put("options", options);
        }
        return m;
    }
}
