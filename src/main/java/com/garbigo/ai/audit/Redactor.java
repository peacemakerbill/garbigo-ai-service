package com.garbigo.ai.audit;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Hides secrets and the middle of personal details before anything is logged, audited or shown to the model. */
public final class Redactor {

    private static final Pattern SECRET_KEY = Pattern.compile(
            "(?i).*(password|passwd|secret|token|apikey|api_key|authorization|otp|cvv|cvc|cardnumber|card_number|"
                    + "privatekey|signature|credential).*");
    private static final Pattern PHONE_KEY = Pattern.compile("(?i).*(phone|msisdn|mobile|till).*");
    private static final Pattern EMAIL_KEY = Pattern.compile("(?i).*(email|recipient|destination|account).*");

    private Redactor() {
    }

    /** True when a field name looks like it holds a secret that must never leave the service. */
    public static boolean isSecretKey(String key) {
        return key != null && (SECRET_KEY.matcher(key).matches() || key.equalsIgnoreCase("pin") || key.endsWith("Pin"));
    }

    /** A copy for showing back to the person who gave the values: only real secrets are hidden. */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> forDisplay(Map<String, Object> args) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (args == null) {
            return out;
        }
        args.forEach((k, v) -> {
            if (isSecretKey(k)) {
                out.put(k, "[hidden]");
            } else if (v instanceof Map<?, ?> m) {
                out.put(k, forDisplay((Map<String, Object>) m));
            } else {
                out.put(k, v);
            }
        });
        return out;
    }

    /** A copy of the arguments that is safe to keep in the audit trail. */
    public static Map<String, Object> forAudit(Map<String, Object> args) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (args == null) {
            return out;
        }
        args.forEach((k, v) -> out.put(k, redactValue(k, v)));
        return out;
    }

    @SuppressWarnings("unchecked")
    private static Object redactValue(String key, Object value) {
        if (value == null) {
            return null;
        }
        if (isSecretKey(key)) {
            return "[hidden]";
        }
        if (value instanceof Map<?, ?> m) {
            return forAudit((Map<String, Object>) m);
        }
        if (value instanceof List<?> list) {
            return list.stream().map(item -> redactValue(key, item)).toList();
        }
        String text = value.toString();
        if (PHONE_KEY.matcher(key).matches()) {
            return maskMiddle(text, 3, 2);
        }
        if (EMAIL_KEY.matcher(key).matches() && text.contains("@")) {
            int at = text.indexOf('@');
            return maskMiddle(text.substring(0, at), 2, 0) + text.substring(at);
        }
        if (text.length() > 200) {
            return text.substring(0, 200) + "...";
        }
        return value;
    }

    public static String maskMiddle(String text, int keepStart, int keepEnd) {
        if (text == null || text.length() <= keepStart + keepEnd + 1) {
            return text == null ? null : "*".repeat(text.length());
        }
        return text.substring(0, keepStart) + "*".repeat(text.length() - keepStart - keepEnd)
                + text.substring(text.length() - keepEnd);
    }
}
