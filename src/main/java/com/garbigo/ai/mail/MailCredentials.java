package com.garbigo.ai.mail;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Turns whatever was typed into MAIL_USERNAME and MAIL_PASSWORD into values a mail server accepts. This is the same
 * logic auth-service uses, so a value that works there works here.
 *
 * <p>People paste a Google App Password in several shapes, and every one of them has to work: as is, in groups of four
 * the way Google shows it, wrapped in quotes, or copied from a web page with non breaking spaces in it. Gmail App
 * Passwords never contain spaces, so for Gmail the spaceless form is tried first. For any other server the password is
 * tried exactly as typed first, and the spaceless form is the fallback.
 */
public final class MailCredentials {

    private MailCredentials() {
    }

    public static String cleanUsername(String raw) {
        return unquote(clean(raw)).replaceAll("\\s+", "");
    }

    /** The passwords worth trying, best guess first. Empty when nothing was given. Never logged, never shown. */
    public static List<String> passwordCandidates(String raw, String host) {
        String base = unquote(clean(raw));
        List<String> candidates = new ArrayList<>();
        if (base.isEmpty()) {
            return candidates;
        }
        String compact = base.replaceAll("\\s+", "");
        if (compact.equals(base)) {
            candidates.add(base);
        } else if (isGoogle(host)) {
            candidates.add(compact);
            candidates.add(base);
        } else {
            candidates.add(base);
            candidates.add(compact);
        }
        return candidates;
    }

    private static boolean isGoogle(String host) {
        if (host == null) {
            return false;
        }
        String lower = host.toLowerCase(Locale.ROOT);
        return lower.contains("gmail") || lower.contains("google");
    }

    private static String clean(String raw) {
        if (raw == null) {
            return "";
        }
        return raw
                .replaceAll("[\\u00A0\\u2007\\u202F\\u2009\\u200A]", " ")
                .replaceAll("[\\u200B\\u200C\\u200D\\u2060\\uFEFF]", "")
                .replaceAll("[\\r\\n]", "")
                .trim();
    }

    private static String unquote(String value) {
        String text = value;
        for (int i = 0; i < 3; i++) {
            if (text.length() < 2) {
                return text;
            }
            char first = text.charAt(0);
            char last = text.charAt(text.length() - 1);
            boolean wrapped = (first == '"' && last == '"')
                    || (first == '\'' && last == '\'')
                    || (first == '`' && last == '`')
                    || (first == '“' && last == '”')
                    || (first == '‘' && last == '’');
            if (!wrapped) {
                return text;
            }
            text = text.substring(1, text.length() - 1).trim();
        }
        return text;
    }
}
