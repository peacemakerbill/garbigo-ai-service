package com.garbigo.ai.doc;

import com.garbigo.ai.doc.DocSpec.Block;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The plain text formats: CSV, Markdown, text and JSON. */
final class TextRenderers {

    private TextRenderers() {
    }

    // CSV

    /** Excel-friendly CSV: a UTF-8 byte order mark, CRLF line ends, and a guard against spreadsheet formulas. */
    static byte[] csv(DocSpec spec) {
        StringBuilder sb = new StringBuilder("\uFEFF");
        List<DocSpec.Table> tables = new ArrayList<>();
        for (Block b : spec.blocks()) {
            if (b instanceof DocSpec.Table t) {
                tables.add(t);
            }
        }
        if (tables.isEmpty()) {
            // no tables: charts and pairs still have rows worth having
            boolean any = false;
            for (Block b : spec.blocks()) {
                if (b instanceof DocSpec.Chart c) {
                    List<String> head = new ArrayList<>();
                    head.add(c.title().isEmpty() ? "Label" : c.title());
                    for (DocSpec.Series s : c.series()) {
                        head.add(s.name());
                    }
                    line(sb, head);
                    for (int i = 0; i < c.labels().size(); i++) {
                        List<String> row = new ArrayList<>();
                        row.add(c.labels().get(i));
                        for (DocSpec.Series s : c.series()) {
                            row.add(i < s.values().size() ? SpecParser.number(s.values().get(i), -1) : "");
                        }
                        line(sb, row);
                    }
                    sb.append("\r\n");
                    any = true;
                } else if (b instanceof DocSpec.Pairs p) {
                    line(sb, List.of(p.title().isEmpty() ? "Item" : p.title(), "Value"));
                    for (DocSpec.Pair x : p.items()) {
                        line(sb, List.of(x.label(), x.value()));
                    }
                    sb.append("\r\n");
                    any = true;
                } else if (b instanceof DocSpec.Metrics m) {
                    line(sb, List.of("Metric", "Value", "Note"));
                    for (DocSpec.Metric x : m.items()) {
                        line(sb, List.of(x.label(), x.value(), x.note()));
                    }
                    sb.append("\r\n");
                    any = true;
                }
            }
            if (!any) {
                line(sb, List.of(spec.title()));
                for (String l : plainLines(spec)) {
                    line(sb, List.of(l));
                }
            }
        } else {
            for (int n = 0; n < tables.size(); n++) {
                DocSpec.Table t = tables.get(n);
                if (tables.size() > 1) {
                    line(sb, List.of(t.title().isEmpty() ? "Table " + (n + 1) : t.title()));
                }
                line(sb, t.columns());
                for (List<String> row : t.rows()) {
                    line(sb, row);
                }
                if (!t.totals().isEmpty()) {
                    line(sb, t.totals());
                }
                if (n < tables.size() - 1) {
                    sb.append("\r\n");
                }
            }
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void line(StringBuilder sb, List<String> cells) {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(cell(cells.get(i)));
        }
        sb.append("\r\n");
    }

    static String cell(String raw) {
        String v = raw == null ? "" : raw;
        if (v.matches("-?\\d{1,3}(,\\d{3})+(\\.\\d+)?")) {
            v = v.replace(",", ""); // plain numbers should stay numbers when the file is opened in a spreadsheet
        }
        if (!v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0 && !v.matches("[-+]?[\\d,]+(\\.\\d+)?%?")) {
            v = "'" + v;
        }
        if (v.indexOf(',') >= 0 || v.indexOf('"') >= 0 || v.indexOf('\n') >= 0 || v.indexOf('\r') >= 0 || v.startsWith(" ") || v.endsWith(" ")) {
            return "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }

    // Markdown

    static byte[] markdown(DocSpec spec) {
        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(spec.title()).append("\n\n");
        if (!spec.subtitle().isEmpty()) {
            sb.append("_").append(spec.subtitle()).append("_\n\n");
        }
        sb.append(spec.date());
        if (!spec.author().isEmpty()) {
            sb.append("  \nPrepared by ").append(spec.author());
        }
        sb.append("\n\n");
        for (Block b : spec.blocks()) {
            switch (b) {
                case DocSpec.Heading h -> sb.append("#".repeat(Math.min(6, h.level() + 1))).append(' ').append(h.text()).append("\n\n");
                case DocSpec.Para p -> sb.append(p.text()).append("\n\n");
                case DocSpec.Bullets l -> {
                    int i = 1;
                    for (String item : l.items()) {
                        sb.append(l.ordered() ? (i++) + ". " : "- ").append(item).append('\n');
                    }
                    sb.append('\n');
                }
                case DocSpec.Table t -> {
                    if (!t.title().isEmpty()) {
                        sb.append("**").append(t.title()).append("**\n\n");
                    }
                    mdRow(sb, t.columns());
                    sb.append('|');
                    for (String a : t.align()) {
                        sb.append(a.equals("right") ? " ---: |" : a.equals("center") ? " :---: |" : " --- |");
                    }
                    sb.append('\n');
                    for (List<String> row : t.rows()) {
                        mdRow(sb, row);
                    }
                    if (!t.totals().isEmpty()) {
                        List<String> bold = new ArrayList<>();
                        for (String x : t.totals()) {
                            bold.add(x.isEmpty() ? "" : "**" + x + "**");
                        }
                        mdRow(sb, bold);
                    }
                    sb.append('\n');
                }
                case DocSpec.Metrics m -> {
                    for (DocSpec.Metric x : m.items()) {
                        sb.append("- **").append(x.label()).append(":** ").append(x.value());
                        if (!x.note().isEmpty()) {
                            sb.append(" (").append(x.note()).append(')');
                        }
                        sb.append('\n');
                    }
                    sb.append('\n');
                }
                case DocSpec.Chart c -> {
                    if (!c.title().isEmpty()) {
                        sb.append("**").append(c.title()).append("**\n\n");
                    }
                    List<String> head = new ArrayList<>();
                    head.add("");
                    for (DocSpec.Series s : c.series()) {
                        head.add(s.name());
                    }
                    mdRow(sb, head);
                    sb.append('|').append(" --- |".repeat(head.size())).append('\n');
                    for (int i = 0; i < c.labels().size(); i++) {
                        List<String> row = new ArrayList<>();
                        row.add(c.labels().get(i));
                        for (DocSpec.Series s : c.series()) {
                            row.add(i < s.values().size() ? SpecParser.number(s.values().get(i), -1) : "");
                        }
                        mdRow(sb, row);
                    }
                    sb.append('\n');
                }
                case DocSpec.Callout c -> {
                    sb.append("> **").append(c.title().isEmpty() ? capital(c.tone()) : c.title()).append("**  \n");
                    for (String l : c.text().split("\n")) {
                        sb.append("> ").append(l).append("  \n");
                    }
                    sb.append('\n');
                }
                case DocSpec.Quote q -> {
                    sb.append("> ").append(q.text().replace("\n", "\n> ")).append('\n');
                    if (!q.by().isEmpty()) {
                        sb.append(">\n> \u2014 ").append(q.by()).append('\n');
                    }
                    sb.append('\n');
                }
                case DocSpec.Pairs p -> {
                    if (!p.title().isEmpty()) {
                        sb.append("**").append(p.title()).append("**\n\n");
                    }
                    for (DocSpec.Pair x : p.items()) {
                        sb.append("- ").append(x.label()).append(": **").append(x.value()).append("**\n");
                    }
                    sb.append('\n');
                }
                case DocSpec.Divider x -> sb.append("---\n\n");
                case DocSpec.PageBreak x -> sb.append("\n");
            }
        }
        return sb.toString().stripTrailing().concat("\n").getBytes(StandardCharsets.UTF_8);
    }

    private static void mdRow(StringBuilder sb, List<String> cells) {
        sb.append('|');
        for (String c : cells) {
            sb.append(' ').append(c.replace("|", "\\|").replace("\n", " ")).append(" |");
        }
        sb.append('\n');
    }

    // Plain text

    static byte[] text(DocSpec spec) {
        StringBuilder sb = new StringBuilder();
        sb.append(spec.title()).append('\n').append("=".repeat(Math.min(72, Math.max(3, spec.title().length())))).append('\n');
        if (!spec.subtitle().isEmpty()) {
            sb.append(spec.subtitle()).append('\n');
        }
        sb.append(spec.date()).append(spec.author().isEmpty() ? "" : "   Prepared by " + spec.author()).append("\n\n");
        for (String l : plainLines(spec)) {
            sb.append(l).append('\n');
        }
        return sb.toString().stripTrailing().concat("\n").getBytes(StandardCharsets.UTF_8);
    }

    static List<String> plainLines(DocSpec spec) {
        List<String> out = new ArrayList<>();
        for (Block b : spec.blocks()) {
            switch (b) {
                case DocSpec.Heading h -> {
                    out.add("");
                    out.add(h.text().toUpperCase(Locale.ROOT));
                    out.add((h.level() == 1 ? "=" : "-").repeat(Math.min(72, Math.max(3, h.text().length()))));
                }
                case DocSpec.Para p -> {
                    out.addAll(List.of(p.text().replace("**", "").split("\n")));
                    out.add("");
                }
                case DocSpec.Bullets l -> {
                    int i = 1;
                    for (String item : l.items()) {
                        out.add((l.ordered() ? (i++) + ". " : "  * ") + item.replace("**", ""));
                    }
                    out.add("");
                }
                case DocSpec.Table t -> {
                    if (!t.title().isEmpty()) {
                        out.add(t.title());
                    }
                    out.addAll(grid(t));
                    out.add("");
                }
                case DocSpec.Metrics m -> {
                    for (DocSpec.Metric x : m.items()) {
                        out.add(x.label() + ": " + x.value() + (x.note().isEmpty() ? "" : "  (" + x.note() + ")"));
                    }
                    out.add("");
                }
                case DocSpec.Chart c -> {
                    if (!c.title().isEmpty()) {
                        out.add(c.title());
                    }
                    for (int i = 0; i < c.labels().size(); i++) {
                        StringBuilder row = new StringBuilder("  " + c.labels().get(i) + ": ");
                        for (int k = 0; k < c.series().size(); k++) {
                            DocSpec.Series s = c.series().get(k);
                            if (k > 0) {
                                row.append(", ");
                            }
                            row.append(c.series().size() > 1 ? s.name() + " " : "").append(i < s.values().size() ? SpecParser.number(s.values().get(i), -1) : "");
                        }
                        out.add(row.toString());
                    }
                    out.add("");
                }
                case DocSpec.Callout c -> {
                    out.add("[" + (c.title().isEmpty() ? capital(c.tone()) : c.title()) + "] " + c.text().replace("**", "").replace("\n", " "));
                    out.add("");
                }
                case DocSpec.Quote q -> {
                    out.add("\"" + q.text() + "\"" + (q.by().isEmpty() ? "" : "  - " + q.by()));
                    out.add("");
                }
                case DocSpec.Pairs p -> {
                    if (!p.title().isEmpty()) {
                        out.add(p.title());
                    }
                    int w = 0;
                    for (DocSpec.Pair x : p.items()) {
                        w = Math.max(w, x.label().length());
                    }
                    for (DocSpec.Pair x : p.items()) {
                        out.add("  " + pad(x.label(), w, "left") + "  " + x.value());
                    }
                    out.add("");
                }
                case DocSpec.Divider x -> {
                    out.add("-".repeat(40));
                    out.add("");
                }
                case DocSpec.PageBreak x -> out.add("");
            }
        }
        return out;
    }

    private static List<String> grid(DocSpec.Table t) {
        int cols = t.columns().size();
        int[] w = new int[cols];
        for (int c = 0; c < cols; c++) {
            w[c] = t.columns().get(c).length();
        }
        List<List<String>> all = new ArrayList<>(t.rows());
        if (!t.totals().isEmpty()) {
            all.add(t.totals());
        }
        for (List<String> r : all) {
            for (int c = 0; c < cols; c++) {
                w[c] = Math.min(36, Math.max(w[c], r.get(c).length()));
            }
        }
        List<String> out = new ArrayList<>();
        out.add(gridRow(t.columns(), w, t.align()));
        StringBuilder rule = new StringBuilder();
        for (int c = 0; c < cols; c++) {
            if (c > 0) {
                rule.append("  ");
            }
            rule.append("-".repeat(w[c]));
        }
        out.add(rule.toString());
        for (int i = 0; i < t.rows().size(); i++) {
            out.add(gridRow(t.rows().get(i), w, t.align()));
        }
        if (!t.totals().isEmpty()) {
            out.add(rule.toString());
            out.add(gridRow(t.totals(), w, t.align()));
        }
        return out;
    }

    private static String gridRow(List<String> row, int[] w, List<String> align) {
        StringBuilder sb = new StringBuilder();
        for (int c = 0; c < w.length; c++) {
            if (c > 0) {
                sb.append("  ");
            }
            String v = row.get(c).replace('\n', ' ');
            if (v.length() > w[c]) {
                v = v.substring(0, Math.max(1, w[c] - 1)) + "\u2026";
            }
            sb.append(pad(v, w[c], align.get(c)));
        }
        return sb.toString().stripTrailing();
    }

    private static String pad(String v, int w, String align) {
        if (v.length() >= w) {
            return v;
        }
        String gap = " ".repeat(w - v.length());
        return align.equals("right") ? gap + v : v + gap;
    }

    // JSON

    /** Data first: tables become lists of records keyed by their column names. */
    static byte[] json(DocSpec spec) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("title", spec.title());
        if (!spec.subtitle().isEmpty()) {
            root.put("subtitle", spec.subtitle());
        }
        root.put("date", spec.date());
        if (!spec.author().isEmpty()) {
            root.put("author", spec.author());
        }
        List<Object> parts = new ArrayList<>();
        for (Block b : spec.blocks()) {
            Map<String, Object> m = new LinkedHashMap<>();
            switch (b) {
                case DocSpec.Heading h -> {
                    m.put("type", "heading");
                    m.put("text", h.text());
                }
                case DocSpec.Para p -> {
                    m.put("type", "paragraph");
                    m.put("text", p.text().replace("**", ""));
                }
                case DocSpec.Bullets l -> {
                    m.put("type", "list");
                    m.put("items", l.items());
                }
                case DocSpec.Table t -> {
                    m.put("type", "table");
                    if (!t.title().isEmpty()) {
                        m.put("title", t.title());
                    }
                    List<Object> records = new ArrayList<>();
                    for (List<String> row : t.rows()) {
                        Map<String, Object> rec = new LinkedHashMap<>();
                        for (int c = 0; c < t.columns().size(); c++) {
                            Double num = SpecParser.parseNumber(row.get(c));
                            boolean plain = num != null && row.get(c).strip().matches("-?[\\d,]+(\\.\\d+)?") && !row.get(c).strip().matches("-?0\\d+.*")
                                    && row.get(c).replace(",", "").length() < 10;
                            rec.put(unique(rec, t.columns().get(c)), plain ? (Object) number(num) : row.get(c));
                        }
                        records.add(rec);
                    }
                    m.put("records", records);
                    if (!t.totals().isEmpty()) {
                        m.put("totals", t.totals());
                    }
                }
                case DocSpec.Metrics k -> {
                    m.put("type", "metrics");
                    List<Object> items = new ArrayList<>();
                    for (DocSpec.Metric x : k.items()) {
                        Map<String, Object> i = new LinkedHashMap<>();
                        i.put("label", x.label());
                        i.put("value", x.value());
                        if (!x.note().isEmpty()) {
                            i.put("note", x.note());
                        }
                        items.add(i);
                    }
                    m.put("items", items);
                }
                case DocSpec.Chart c -> {
                    m.put("type", "chart");
                    m.put("kind", c.kind());
                    if (!c.title().isEmpty()) {
                        m.put("title", c.title());
                    }
                    m.put("labels", c.labels());
                    List<Object> series = new ArrayList<>();
                    for (DocSpec.Series s : c.series()) {
                        Map<String, Object> i = new LinkedHashMap<>();
                        i.put("name", s.name());
                        i.put("values", s.values());
                        series.add(i);
                    }
                    m.put("series", series);
                }
                case DocSpec.Callout c -> {
                    m.put("type", "callout");
                    m.put("tone", c.tone());
                    if (!c.title().isEmpty()) {
                        m.put("title", c.title());
                    }
                    m.put("text", c.text().replace("**", ""));
                }
                case DocSpec.Quote q -> {
                    m.put("type", "quote");
                    m.put("text", q.text());
                    if (!q.by().isEmpty()) {
                        m.put("by", q.by());
                    }
                }
                case DocSpec.Pairs p -> {
                    m.put("type", "details");
                    if (!p.title().isEmpty()) {
                        m.put("title", p.title());
                    }
                    Map<String, Object> items = new LinkedHashMap<>();
                    for (DocSpec.Pair x : p.items()) {
                        items.put(unique(items, x.label()), x.value());
                    }
                    m.put("items", items);
                }
                default -> {
                    continue;
                }
            }
            parts.add(m);
        }
        root.put("content", parts);
        StringBuilder sb = new StringBuilder();
        pretty(sb, root, 0);
        return sb.append('\n').toString().getBytes(StandardCharsets.UTF_8);
    }

    private static Object number(double v) {
        return v == Math.rint(v) && Math.abs(v) < 1e15 ? (Object) (long) v : (Object) v;
    }

    private static String unique(Map<String, Object> map, String key) {
        String k = key.isEmpty() ? "column" : key;
        String out = k;
        int n = 2;
        while (map.containsKey(out)) {
            out = k + " " + n++;
        }
        return out;
    }

    private static void pretty(StringBuilder sb, Object o, int depth) {
        String pad = "  ".repeat(depth + 1);
        String end = "  ".repeat(depth);
        if (o instanceof Map<?, ?> m) {
            if (m.isEmpty()) {
                sb.append("{}");
                return;
            }
            sb.append("{\n");
            int i = 0;
            for (Map.Entry<?, ?> e : m.entrySet()) {
                sb.append(pad).append(quote(String.valueOf(e.getKey()))).append(": ");
                pretty(sb, e.getValue(), depth + 1);
                sb.append(++i < m.size() ? ",\n" : "\n");
            }
            sb.append(end).append('}');
        } else if (o instanceof List<?> l) {
            if (l.isEmpty()) {
                sb.append("[]");
                return;
            }
            boolean flat = l.stream().allMatch(x -> x instanceof String || x instanceof Number) && l.size() <= 12;
            if (flat) {
                sb.append('[');
                for (int i = 0; i < l.size(); i++) {
                    pretty(sb, l.get(i), depth + 1);
                    if (i < l.size() - 1) {
                        sb.append(", ");
                    }
                }
                sb.append(']');
                return;
            }
            sb.append("[\n");
            for (int i = 0; i < l.size(); i++) {
                sb.append(pad);
                pretty(sb, l.get(i), depth + 1);
                sb.append(i < l.size() - 1 ? ",\n" : "\n");
            }
            sb.append(end).append(']');
        } else if (o instanceof Number n) {
            sb.append(n instanceof Double dv && (dv.isNaN() || dv.isInfinite()) ? "null" : n.toString());
        } else if (o instanceof Boolean) {
            sb.append(o);
        } else if (o == null) {
            sb.append("null");
        } else {
            sb.append(quote(String.valueOf(o)));
        }
    }

    private static String quote(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }

    private static String capital(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
