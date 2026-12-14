package com.garbigo.ai.doc;

import com.garbigo.ai.doc.DocSpec.Block;
import com.garbigo.ai.exception.DocumentException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Turns what the assistant sends (or what was saved earlier) into a {@link DocSpec}. The input is untrusted, so every
 * size is limited and every mistake is reported in words the assistant can act on.
 *
 * <p>Tables can carry their rows, or name a tool whose full answer from earlier in the same turn supplies them. That is
 * how a report of hundreds of rows is made without the assistant having to write every row out itself.
 */
public final class SpecParser {

    /** Where tables get rows from when they name a source tool. */
    public interface Results {
        /** The full answer of the latest call of this tool in the current turn, as parsed JSON, or null. */
        Object latest(String tool);
    }

    public record Limits(int maxBlocks, int maxRowsPerTable, int maxTotalRows, int maxColumns) {
        public static Limits standard() {
            return new Limits(200, 5000, 20000, 30);
        }
    }

    private static final Set<String> TYPES = Set.of("heading", "paragraph", "bullets", "table", "metrics", "chart",
            "callout", "quote", "pairs", "divider", "page_break");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DAY_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH);
    private static final String[] LIST_KEYS = {"content", "items", "data", "results", "records", "rows", "list", "entries"};

    private final Limits limits;
    private final Results results;
    private final ZoneId zone;
    private int totalRows;

    public SpecParser(Limits limits, Results results, ZoneId zone) {
        this.limits = limits;
        this.results = results == null ? tool -> null : results;
        this.zone = zone == null ? ZoneId.of("Africa/Nairobi") : zone;
    }

    @SuppressWarnings("unchecked")
    public DocSpec parse(Map<String, Object> in) {
        String title = text(in.get("title"), 160);
        if (title.isEmpty()) {
            throw new DocumentException("The document needs a title.");
        }
        Object rawBlocks = in.get("blocks");
        if (!(rawBlocks instanceof List<?> list) || list.isEmpty()) {
            throw new DocumentException("The document needs at least one block in \"blocks\".");
        }
        if (list.size() > limits.maxBlocks()) {
            throw new DocumentException("That is too many blocks. Keep it under " + limits.maxBlocks() + ".");
        }
        List<Block> blocks = new ArrayList<>();
        int index = 0;
        for (Object o : list) {
            index++;
            if (!(o instanceof Map<?, ?> m)) {
                throw new DocumentException("Block " + index + " must be an object with a \"type\".");
            }
            blocks.add(block((Map<String, Object>) m, index));
        }
        String date = text(in.get("date"), 40);
        if (date.isEmpty()) {
            date = ZonedDateTime.now(zone).format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH));
        }
        String fileName = safeName(text(in.get("fileName"), 80));
        if (fileName.isEmpty()) {
            fileName = safeName(title);
        }
        return new DocSpec(title, text(in.get("subtitle"), 200), text(in.get("author"), 80), date, fileName, blocks);
    }

    @SuppressWarnings("unchecked")
    private Block block(Map<String, Object> m, int n) {
        String type = text(m.get("type"), 30).toLowerCase(Locale.ROOT).replace('-', '_');
        if (type.equals("text")) {
            type = "paragraph";
        }
        if (type.equals("list")) {
            type = "bullets";
        }
        if (type.equals("key_values") || type.equals("details")) {
            type = "pairs";
        }
        if (type.equals("pagebreak")) {
            type = "page_break";
        }
        if (!TYPES.contains(type)) {
            throw new DocumentException("Block " + n + " has type \"" + type + "\". Use one of: "
                    + String.join(", ", TYPES.stream().sorted().toList()) + ".");
        }
        switch (type) {
            case "heading": {
                String t = need(m, "text", 200, n);
                int level = m.get("level") instanceof Number num ? Math.max(1, Math.min(3, num.intValue())) : 1;
                return new DocSpec.Heading(level, t);
            }
            case "paragraph":
                return new DocSpec.Para(need(m, "text", 8000, n));
            case "bullets": {
                List<String> items = strings(m.get("items"), 120, 600);
                if (items.isEmpty()) {
                    throw new DocumentException("Block " + n + " (bullets) needs \"items\".");
                }
                return new DocSpec.Bullets(Boolean.TRUE.equals(m.get("ordered")), items);
            }
            case "table":
                return table(m, n);
            case "metrics": {
                List<DocSpec.Metric> items = new ArrayList<>();
                if (m.get("items") instanceof List<?> raw) {
                    for (Object o : raw) {
                        if (o instanceof Map<?, ?> mm && items.size() < 12) {
                            Map<String, Object> x = (Map<String, Object>) mm;
                            String label = text(x.get("label"), 60);
                            String value = scalar(x.get("value"), 40);
                            if (!label.isEmpty() && !value.isEmpty()) {
                                items.add(new DocSpec.Metric(label, value, text(x.get("note"), 80)));
                            }
                        }
                    }
                }
                if (items.isEmpty()) {
                    throw new DocumentException("Block " + n + " (metrics) needs \"items\" with a label and a value each.");
                }
                return new DocSpec.Metrics(items);
            }
            case "chart":
                return chart(m, n);
            case "callout": {
                String tone = text(m.get("tone"), 12).toLowerCase(Locale.ROOT);
                if (!Set.of("info", "success", "warning", "danger").contains(tone)) {
                    tone = "info";
                }
                return new DocSpec.Callout(tone, text(m.get("title"), 100), need(m, "text", 2000, n));
            }
            case "quote":
                return new DocSpec.Quote(need(m, "text", 1500, n), text(m.get("by"), 100));
            case "pairs": {
                List<DocSpec.Pair> items = new ArrayList<>();
                if (m.get("items") instanceof List<?> raw) {
                    for (Object o : raw) {
                        if (o instanceof Map<?, ?> mm && items.size() < 60) {
                            Map<String, Object> x = (Map<String, Object>) mm;
                            String label = text(x.get("label"), 80);
                            if (!label.isEmpty()) {
                                items.add(new DocSpec.Pair(label, scalar(x.get("value"), 400)));
                            }
                        }
                    }
                }
                if (items.isEmpty()) {
                    throw new DocumentException("Block " + n + " (pairs) needs \"items\" with a label and a value each.");
                }
                return new DocSpec.Pairs(text(m.get("title"), 100), items);
            }
            case "divider":
                return new DocSpec.Divider();
            default:
                return new DocSpec.PageBreak();
        }
    }

    // tables

    private record Col(String key, String label, String align, String format) {
    }

    @SuppressWarnings("unchecked")
    private Block table(Map<String, Object> m, int n) {
        List<Col> cols = new ArrayList<>();
        Object rawCols = m.get("columns");
        boolean objectColumns = false;
        if (rawCols instanceof List<?> list) {
            for (Object o : list) {
                if (o instanceof Map<?, ?> mm) {
                    Map<String, Object> c = (Map<String, Object>) mm;
                    String key = text(c.get("key"), 80);
                    String label = text(c.get("label"), 80);
                    if (key.isEmpty() && label.isEmpty()) {
                        continue;
                    }
                    cols.add(new Col(key.isEmpty() ? label : key, label.isEmpty() ? humanise(key) : label,
                            text(c.get("align"), 8).toLowerCase(Locale.ROOT), text(c.get("format"), 12).toLowerCase(Locale.ROOT)));
                    objectColumns = true;
                } else if (o != null) {
                    String label = text(o, 80);
                    cols.add(new Col(label, label, "", ""));
                }
            }
        }
        List<List<String>> rows = new ArrayList<>();

        if (m.get("source") instanceof Map<?, ?> src) {
            Map<String, Object> source = (Map<String, Object>) src;
            String tool = text(source.get("tool"), 80);
            Object root = results.latest(tool);
            if (root == null) {
                throw new DocumentException("Block " + n + " names the source tool \"" + tool + "\", but it has not been "
                        + "called in this turn. Call it first, then build the table from it.");
            }
            List<?> items = findList(root, text(source.get("path"), 120));
            if (items == null) {
                throw new DocumentException("Block " + n + ": the answer of \"" + tool + "\" has no list at path \""
                        + text(source.get("path"), 120) + "\". Give the \"path\" of the list, for example content.");
            }
            int cap = source.get("limit") instanceof Number num ? Math.max(1, num.intValue()) : limits.maxRowsPerTable();
            cap = Math.min(cap, limits.maxRowsPerTable());
            if (cols.isEmpty() && !items.isEmpty() && items.get(0) instanceof Map<?, ?> first) {
                for (Map.Entry<?, ?> e : first.entrySet()) {
                    if (cols.size() >= 8) {
                        break;
                    }
                    Object v = e.getValue();
                    if (v == null || v instanceof Map || v instanceof List) {
                        continue;
                    }
                    String key = String.valueOf(e.getKey());
                    if (com.garbigo.ai.util.Redactor.isSecretKey(key)) {
                        continue;
                    }
                    cols.add(new Col(key, humanise(key), "", ""));
                }
            }
            if (cols.isEmpty()) {
                throw new DocumentException("Block " + n + ": say which \"columns\" to show, each with a \"key\" and a \"label\".");
            }
            checkColumns(cols, n);
            for (Object item : items) {
                if (rows.size() >= cap) {
                    break;
                }
                List<String> row = new ArrayList<>();
                for (Col c : cols) {
                    row.add(format(pathValue(item, c.key()), c.format()));
                }
                rows.add(row);
            }
        } else {
            checkColumns(cols, n);
            if (cols.isEmpty()) {
                throw new DocumentException("Block " + n + " (table) needs \"columns\".");
            }
            if (m.get("rows") instanceof List<?> raw) {
                for (Object r : raw) {
                    if (rows.size() >= limits.maxRowsPerTable()) {
                        break;
                    }
                    List<String> row = new ArrayList<>();
                    if (r instanceof List<?> cells) {
                        for (int i = 0; i < cols.size(); i++) {
                            row.add(i < cells.size() ? format(cells.get(i), cols.get(i).format()) : "");
                        }
                    } else if (r instanceof Map<?, ?> obj && objectColumns) {
                        for (Col c : cols) {
                            row.add(format(obj.get(c.key()), c.format()));
                        }
                    } else {
                        throw new DocumentException("Block " + n + ": every row must be a list of cells, one per column.");
                    }
                    rows.add(row);
                }
            }
        }
        totalRows += rows.size();
        if (totalRows > limits.maxTotalRows()) {
            throw new DocumentException("That is too many table rows for one document. Keep it under "
                    + limits.maxTotalRows() + ".");
        }

        List<String> columnLabels = new ArrayList<>();
        for (Col c : cols) {
            columnLabels.add(c.label());
        }
        List<String> align = new ArrayList<>();
        for (int i = 0; i < cols.size(); i++) {
            String a = cols.get(i).align();
            if (!Set.of("left", "right", "center").contains(a)) {
                a = looksNumeric(rows, i) ? "right" : "left";
            }
            align.add(a);
        }
        List<String> totals = new ArrayList<>();
        Object sum = m.get("sum_columns");
        if (sum instanceof List<?> sums && !sums.isEmpty() && !rows.isEmpty()) {
            double[] acc = new double[cols.size()];
            boolean[] on = new boolean[cols.size()];
            for (Object s : sums) {
                int idx = columnIndex(cols, s);
                if (idx >= 0) {
                    on[idx] = true;
                }
            }
            for (List<String> row : rows) {
                for (int i = 0; i < cols.size(); i++) {
                    if (on[i]) {
                        Double v = parseNumber(row.get(i));
                        if (v != null) {
                            acc[i] += v;
                        }
                    }
                }
            }
            for (int i = 0; i < cols.size(); i++) {
                if (on[i]) {
                    totals.add(number(acc[i], cols.get(i).format().equals("money") ? 2 : -1));
                } else {
                    totals.add(i == 0 ? "Total" : "");
                }
            }
            if (on[0]) {
                totals.set(0, number(acc[0], -1));
            }
        } else if (m.get("totals") instanceof List<?> t && !t.isEmpty()) {
            for (int i = 0; i < cols.size(); i++) {
                totals.add(i < t.size() ? scalar(t.get(i), 80) : "");
            }
        }
        return new DocSpec.Table(text(m.get("title"), 140), columnLabels, rows, totals, align);
    }

    private void checkColumns(List<Col> cols, int n) {
        if (cols.size() > limits.maxColumns()) {
            throw new DocumentException("Block " + n + " has too many columns. Keep it under " + limits.maxColumns() + ".");
        }
    }

    private static int columnIndex(List<Col> cols, Object ref) {
        if (ref instanceof Number num) {
            int i = num.intValue();
            return i >= 0 && i < cols.size() ? i : -1;
        }
        String s = String.valueOf(ref).strip();
        for (int i = 0; i < cols.size(); i++) {
            if (cols.get(i).label().equalsIgnoreCase(s) || cols.get(i).key().equalsIgnoreCase(s)) {
                return i;
            }
        }
        return -1;
    }

    private static boolean looksNumeric(List<List<String>> rows, int col) {
        int filled = 0;
        int numeric = 0;
        for (List<String> row : rows) {
            String cell = row.get(col).strip();
            if (cell.isEmpty()) {
                continue;
            }
            filled++;
            if (parseNumber(cell) != null) {
                numeric++;
            }
        }
        return filled > 0 && numeric * 10 >= filled * 8;
    }

    /** A number from text such as 1,500 or KES 1,500.50 or 12.5%. Null when the text is not a number. */
    public static Double parseNumber(String text) {
        if (text == null) {
            return null;
        }
        String s = text.strip().replaceAll("^[A-Za-z]{1,3}\\s?", "").replaceAll("^[$€£]\\s?", "");
        s = s.replace(",", "").replace("%", "").strip();
        if (s.isEmpty() || !s.matches("[+-]?\\d+(\\.\\d+)?")) {
            return null;
        }
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private Block chart(Map<String, Object> m, int n) {
        String kind = text(m.get("kind"), 10).toLowerCase(Locale.ROOT);
        if (kind.isEmpty()) {
            kind = text(m.get("chart"), 10).toLowerCase(Locale.ROOT);
        }
        if (!Set.of("bar", "line", "pie", "donut").contains(kind)) {
            kind = "bar";
        }
        List<String> labels = strings(m.get("labels"), 60, 40);
        List<DocSpec.Series> series = new ArrayList<>();
        if (m.get("series") instanceof List<?> raw) {
            for (Object o : raw) {
                if (o instanceof Map<?, ?> mm && series.size() < 6) {
                    Map<String, Object> x = (Map<String, Object>) mm;
                    List<Double> values = new ArrayList<>();
                    if (x.get("values") instanceof List<?> vs) {
                        for (Object v : vs) {
                            if (v instanceof Number num && !Double.isNaN(num.doubleValue()) && !Double.isInfinite(num.doubleValue())) {
                                values.add(num.doubleValue());
                            } else {
                                Double parsed = parseNumber(v == null ? null : String.valueOf(v));
                                values.add(parsed == null ? 0.0 : parsed);
                            }
                            if (values.size() >= 60) {
                                break;
                            }
                        }
                    }
                    String name = text(x.get("name"), 40);
                    series.add(new DocSpec.Series(name.isEmpty() ? "Series " + (series.size() + 1) : name, values));
                }
            }
        }
        if (labels.isEmpty() || series.isEmpty() || series.get(0).values().isEmpty()) {
            throw new DocumentException("Block " + n + " (chart) needs \"labels\" and \"series\" with a list of numbers each.");
        }
        return new DocSpec.Chart(kind, text(m.get("title"), 120), labels, series, text(m.get("unit"), 20));
    }

    // values

    private static List<?> findList(Object root, String path) {
        Object node = root;
        if (!path.isEmpty()) {
            for (String part : path.split("\\.")) {
                if (node instanceof Map<?, ?> map) {
                    node = map.get(part);
                } else {
                    return null;
                }
            }
        }
        if (node instanceof List<?> list) {
            return list;
        }
        if (node instanceof Map<?, ?> map) {
            for (String key : LIST_KEYS) {
                if (map.get(key) instanceof List<?> list) {
                    return list;
                }
            }
            for (Object v : map.values()) {
                if (v instanceof List<?> list && !list.isEmpty() && list.get(0) instanceof Map) {
                    return list;
                }
            }
        }
        return null;
    }

    private static Object pathValue(Object item, String key) {
        Object node = item;
        for (String part : key.split("\\.")) {
            if (node instanceof Map<?, ?> m) {
                node = m.get(part);
            } else {
                return null;
            }
        }
        return node;
    }

    private String format(Object v, String how) {
        if (v == null) {
            return "";
        }
        if (v instanceof Boolean b) {
            return b ? "Yes" : "No";
        }
        if (v instanceof Number num) {
            return switch (how) {
                case "money" -> number(num.doubleValue(), 2);
                case "int" -> number(Math.rint(num.doubleValue()), 0);
                case "percent" -> number(num.doubleValue(), -1) + "%";
                default -> number(num.doubleValue(), -1);
            };
        }
        if (v instanceof List<?> list) {
            List<String> parts = new ArrayList<>();
            for (Object o : list) {
                parts.add(format(o, ""));
            }
            return clip(String.join(", ", parts), 500);
        }
        if (v instanceof Map<?, ?>) {
            return "";
        }
        String s = String.valueOf(v);
        if (how.equals("date") || how.equals("datetime") || looksLikeIso(s)) {
            String formatted = date(s, how.equals("datetime") || (s.length() > 10 && !how.equals("date")));
            if (formatted != null) {
                return formatted;
            }
        }
        return clip(clean(s), 500);
    }

    private static boolean looksLikeIso(String s) {
        return s.length() >= 10 && s.charAt(4) == '-' && s.charAt(7) == '-' && Character.isDigit(s.charAt(0));
    }

    private String date(String s, boolean withTime) {
        try {
            if (s.length() == 10) {
                return LocalDate.parse(s).format(DAY);
            }
            Instant at;
            try {
                at = Instant.parse(s);
            } catch (Exception e) {
                at = OffsetDateTime.parse(s).toInstant();
            }
            ZonedDateTime z = at.atZone(zone);
            return withTime ? z.format(DAY_TIME) : z.format(DAY);
        } catch (Exception e) {
            try {
                ZonedDateTime z = java.time.LocalDateTime.parse(s).atZone(zone);
                return withTime ? z.format(DAY_TIME) : z.format(DAY);
            } catch (Exception ignored) {
                return null;
            }
        }
    }

    /** A number with thousands separators. decimals -1 means as many as needed, up to two. */
    public static String number(double v, int decimals) {
        if (decimals < 0) {
            if (v == Math.rint(v) && Math.abs(v) < 1e15) {
                return String.format(Locale.ROOT, "%,.0f", v);
            }
            String s = String.format(Locale.ROOT, "%,.2f", v);
            return s.endsWith("0") ? s.substring(0, s.length() - 1) : s;
        }
        return String.format(Locale.ROOT, "%,." + decimals + "f", v);
    }

    private static String scalar(Object v, int max) {
        if (v == null) {
            return "";
        }
        if (v instanceof Number num) {
            return number(num.doubleValue(), -1);
        }
        if (v instanceof Boolean b) {
            return b ? "Yes" : "No";
        }
        return clip(clean(String.valueOf(v)), max);
    }

    private String need(Map<String, Object> m, String key, int max, int n) {
        String v = text(m.get(key), max);
        if (v.isEmpty()) {
            throw new DocumentException("Block " + n + " needs \"" + key + "\".");
        }
        return v;
    }

    private static List<String> strings(Object o, int maxItems, int maxLen) {
        List<String> out = new ArrayList<>();
        if (o instanceof List<?> list) {
            for (Object x : list) {
                String s = scalar(x, maxLen);
                if (!s.isEmpty() && out.size() < maxItems) {
                    out.add(s);
                }
            }
        }
        return out;
    }

    /** Text with control characters removed, trimmed, and cut to a length. Line breaks stay. */
    static String text(Object o, int max) {
        if (o == null) {
            return "";
        }
        String s = String.valueOf(o).replace("\r\n", "\n").replace('\r', '\n').replace('\t', ' ');
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 32 || c == '\n') {
                sb.append(c);
            }
        }
        String t = sb.toString().strip();
        return t.length() > max ? t.substring(0, max) : t;
    }

    private static String clean(String s) {
        return s.replaceAll("[\\p{Cntrl}&&[^\\n]]", " ").replaceAll("\\s*\\n\\s*", " ").strip();
    }

    private static String clip(String s, int max) {
        return s.length() > max ? s.substring(0, max - 1) + "…" : s;
    }

    static String humanise(String key) {
        String last = key.contains(".") ? key.substring(key.lastIndexOf('.') + 1) : key;
        String spaced = last.replaceAll("([a-z])([A-Z])", "$1 $2").replace('_', ' ').replace('-', ' ').strip();
        return spaced.isEmpty() ? spaced : Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }

    /** A file name without path marks or odd characters. */
    public static String safeName(String s) {
        String t = s.strip().replaceAll("[^\\p{L}\\p{N}._ -]", "").replaceAll("\\s+", "-").replaceAll("-{2,}", "-");
        t = t.replaceAll("^[.-]+", "");
        if (t.length() > 70) {
            t = t.substring(0, 70);
        }
        return t;
    }
}
