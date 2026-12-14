package com.garbigo.ai.mail;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A very small template engine for the email files in {@code src/main/resources/templates/email}. It does only what
 * those files need, so they stay easy to read and to edit:
 *
 * <ul>
 *   <li>{@code {{name}}} writes a value with &amp; &lt; &gt; and quotes made safe. This is the normal way.</li>
 *   <li>{@code {{{name}}}} writes a value as it is, for HTML the service has already made safe.</li>
 *   <li>{@code {{#if name}} ... {{else}} ... {{/if}}} and {@code {{#unless name}} ... {{/unless}}} show a part or not.</li>
 *   <li>{@code {{#each name}} ... {{/each}}} repeats a part for each item of a list. Inside it, the item's own fields come first.</li>
 *   <li>{@code {{> partials/footer}}} puts another file here.</li>
 *   <li>{@code {{! a note }}} is a comment and is not written.</li>
 * </ul>
 *
 * Each line of a file is trimmed and the lines are joined with nothing in between, so the layout of the file does not
 * change how the email looks. Keep a sentence on one line. A name that has no value writes nothing.
 */
final class MailTemplateEngine {

    private static final String ROOT = "/templates/email/";
    private static final int MAX_DEPTH = 12;
    private static final Map<String, List<Node>> CACHE = new ConcurrentHashMap<>();

    private MailTemplateEngine() {
    }

    // nodes

    private sealed interface Node permits Text, Var, Cond, Each, Include {
    }

    private record Text(String text) implements Node {
    }

    private record Var(String key, boolean raw) implements Node {
    }

    private record Cond(String key, boolean negate, List<Node> yes, List<Node> no) implements Node {
    }

    private record Each(String key, List<Node> body) implements Node {
    }

    private record Include(String name) implements Node {
    }

    private record Scope(Map<String, Object> vars, Scope parent) {
        boolean has(String key) {
            for (Scope s = this; s != null; s = s.parent) {
                if (s.vars.containsKey(key)) {
                    return true;
                }
            }
            return false;
        }

        Object get(String key) {
            for (Scope s = this; s != null; s = s.parent) {
                if (s.vars.containsKey(key)) {
                    return s.vars.get(key);
                }
            }
            return null;
        }
    }

    // use

    /** Fills the template file {@code name} (without .html) with the values and returns the result. */
    static String render(String name, Map<String, Object> values) {
        StringBuilder out = new StringBuilder(8192);
        write(template(name), new Scope(values, null), out, 0);
        return out.toString();
    }

    /** Makes text safe to put in HTML, text content and quoted attributes alike. */
    static String escape(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            switch (ch) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                default -> {
                    if (ch >= 0x20 || ch == '\n' || ch == '\t') {
                        sb.append(ch);
                    }
                }
            }
        }
        return sb.toString();
    }

    // writing

    private static void write(List<Node> nodes, Scope scope, StringBuilder out, int depth) {
        if (depth > MAX_DEPTH) {
            throw new IllegalStateException("Email templates include each other too deeply");
        }
        for (Node n : nodes) {
            switch (n) {
                case Text t -> out.append(t.text());
                case Var v -> {
                    Object value = scope.get(v.key());
                    if (value != null) {
                        out.append(v.raw() ? String.valueOf(value) : escape(String.valueOf(value)));
                    }
                }
                case Cond c -> write(truthy(scope.get(c.key())) != c.negate() ? c.yes() : c.no(), scope, out, depth + 1);
                case Each e -> {
                    if (scope.get(e.key()) instanceof Collection<?> items) {
                        for (Object item : items) {
                            Scope inner = item instanceof Map<?, ?> m ? new Scope(castMap(m), scope) : new Scope(Map.of("this", item), scope);
                            write(e.body(), inner, out, depth + 1);
                        }
                    }
                }
                case Include i -> write(template(i.name()), scope, out, depth + 1);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castMap(Map<?, ?> m) {
        return (Map<String, Object>) m;
    }

    private static boolean truthy(Object v) {
        if (v == null) {
            return false;
        }
        if (v instanceof Boolean b) {
            return b;
        }
        if (v instanceof CharSequence s) {
            return !s.toString().isBlank();
        }
        if (v instanceof Collection<?> c) {
            return !c.isEmpty();
        }
        if (v instanceof Number n) {
            return n.doubleValue() != 0;
        }
        return true;
    }

    // reading

    private static List<Node> template(String name) {
        return CACHE.computeIfAbsent(name, n -> parse(n, load(n)));
    }

    private static String load(String name) {
        try (InputStream in = MailTemplateEngine.class.getResourceAsStream(ROOT + name + ".html")) {
            if (in == null) {
                throw new IllegalStateException("Email template not found: templates/email/" + name + ".html");
            }
            String raw = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            StringBuilder sb = new StringBuilder(raw.length());
            for (String line : raw.split("\r?\n")) {
                sb.append(line.strip());
            }
            return sb.toString();
        } catch (IOException e) {
            throw new IllegalStateException("Email template could not be read: " + name, e);
        }
    }

    private static final class Frame {
        final String kind;
        final String key;
        final List<Node> body = new ArrayList<>();
        List<Node> otherwise;

        Frame(String kind, String key) {
            this.kind = kind;
            this.key = key;
        }

        List<Node> target() {
            return otherwise != null ? otherwise : body;
        }
    }

    private static List<Node> parse(String name, String src) {
        Deque<Frame> stack = new ArrayDeque<>();
        stack.push(new Frame("root", null));
        int i = 0;
        while (i < src.length()) {
            int open = src.indexOf("{{", i);
            if (open < 0) {
                stack.peek().target().add(new Text(src.substring(i)));
                break;
            }
            if (open > i) {
                stack.peek().target().add(new Text(src.substring(i, open)));
            }
            boolean raw = src.startsWith("{{{", open);
            int close = src.indexOf(raw ? "}}}" : "}}", open + (raw ? 3 : 2));
            if (close < 0) {
                throw new IllegalStateException(name + ": a {{ is never closed");
            }
            String tag = src.substring(open + (raw ? 3 : 2), close).strip();
            i = close + (raw ? 3 : 2);
            if (tag.startsWith("!")) {
                continue;
            }
            if (tag.startsWith(">")) {
                stack.peek().target().add(new Include(tag.substring(1).strip()));
            } else if (tag.startsWith("#if ") || tag.startsWith("#unless ") || tag.startsWith("#each ")) {
                int cut = tag.indexOf(' ');
                stack.push(new Frame(tag.substring(1, cut), tag.substring(cut + 1).strip()));
            } else if (tag.equals("else")) {
                Frame f = stack.peek();
                if (!(f.kind.equals("if") || f.kind.equals("unless")) || f.otherwise != null) {
                    throw new IllegalStateException(name + ": {{else}} is not inside an if");
                }
                f.otherwise = new ArrayList<>();
            } else if (tag.startsWith("/")) {
                String kind = tag.substring(1).strip();
                Frame f = stack.pop();
                if (stack.isEmpty() || !f.kind.equals(kind)) {
                    throw new IllegalStateException(name + ": {{/" + kind + "}} does not match what was opened");
                }
                Node node = kind.equals("each")
                        ? new Each(f.key, f.body)
                        : new Cond(f.key, kind.equals("unless"), f.body, f.otherwise == null ? List.of() : f.otherwise);
                stack.peek().target().add(node);
            } else {
                stack.peek().target().add(new Var(tag, raw));
            }
        }
        if (stack.size() != 1) {
            throw new IllegalStateException(name + ": {{#" + stack.peek().kind + " " + stack.peek().key + "}} is never closed");
        }
        return stack.pop().body;
    }
}
