package com.garbigo.ai.doc;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What a document says, apart from how it looks. The content is a list of blocks. The same spec is saved with the
 * document and turned into any file format on request.
 */
public record DocSpec(String title, String subtitle, String author, String date, String fileName, List<Block> blocks) {

    /** One piece of content. */
    public sealed interface Block permits Heading, Para, Bullets, Table, Metrics, Chart, Callout, Quote, Pairs, Divider, PageBreak {
    }

    public record Heading(int level, String text) implements Block {
    }

    public record Para(String text) implements Block {
    }

    public record Bullets(boolean ordered, List<String> items) implements Block {
    }

    /** align holds left, right or center for every column. totals is empty or one cell per column. */
    public record Table(String title, List<String> columns, List<List<String>> rows, List<String> totals,
                        List<String> align) implements Block {
    }

    public record Metric(String label, String value, String note) {
    }

    public record Metrics(List<Metric> items) implements Block {
    }

    public record Series(String name, List<Double> values) {
    }

    /** kind is bar, line, pie or donut. */
    public record Chart(String kind, String title, List<String> labels, List<Series> series, String unit) implements Block {
    }

    /** tone is info, success, warning or danger. */
    public record Callout(String tone, String title, String text) implements Block {
    }

    public record Quote(String text, String by) implements Block {
    }

    public record Pair(String label, String value) {
    }

    public record Pairs(String title, List<Pair> items) implements Block {
    }

    public record Divider() implements Block {
    }

    public record PageBreak() implements Block {
    }

    /** The saved form of the spec. Reading it back with {@link SpecParser} gives the same document. */
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("title", title);
        m.put("subtitle", subtitle);
        m.put("author", author);
        m.put("date", date);
        m.put("fileName", fileName);
        List<Object> out = new ArrayList<>();
        for (Block b : blocks) {
            out.add(blockMap(b));
        }
        m.put("blocks", out);
        return m;
    }

    private static Map<String, Object> blockMap(Block b) {
        Map<String, Object> m = new LinkedHashMap<>();
        switch (b) {
            case Heading h -> {
                m.put("type", "heading");
                m.put("level", h.level());
                m.put("text", h.text());
            }
            case Para p -> {
                m.put("type", "paragraph");
                m.put("text", p.text());
            }
            case Bullets l -> {
                m.put("type", "bullets");
                m.put("ordered", l.ordered());
                m.put("items", l.items());
            }
            case Table t -> {
                m.put("type", "table");
                m.put("title", t.title());
                m.put("columns", t.columns());
                m.put("rows", t.rows());
                m.put("totals", t.totals());
                m.put("align", t.align());
            }
            case Metrics k -> {
                m.put("type", "metrics");
                List<Object> items = new ArrayList<>();
                for (Metric x : k.items()) {
                    Map<String, Object> i = new LinkedHashMap<>();
                    i.put("label", x.label());
                    i.put("value", x.value());
                    i.put("note", x.note());
                    items.add(i);
                }
                m.put("items", items);
            }
            case Chart c -> {
                m.put("type", "chart");
                m.put("kind", c.kind());
                m.put("title", c.title());
                m.put("labels", c.labels());
                List<Object> series = new ArrayList<>();
                for (Series s : c.series()) {
                    Map<String, Object> i = new LinkedHashMap<>();
                    i.put("name", s.name());
                    i.put("values", s.values());
                    series.add(i);
                }
                m.put("series", series);
                m.put("unit", c.unit());
            }
            case Callout c -> {
                m.put("type", "callout");
                m.put("tone", c.tone());
                m.put("title", c.title());
                m.put("text", c.text());
            }
            case Quote q -> {
                m.put("type", "quote");
                m.put("text", q.text());
                m.put("by", q.by());
            }
            case Pairs p -> {
                m.put("type", "pairs");
                m.put("title", p.title());
                List<Object> items = new ArrayList<>();
                for (Pair x : p.items()) {
                    items.add(Map.of("label", x.label(), "value", x.value()));
                }
                m.put("items", items);
            }
            case Divider d -> m.put("type", "divider");
            case PageBreak p -> m.put("type", "page_break");
        }
        return m;
    }

    /** How many table rows the whole document holds. */
    public int rowCount() {
        int n = 0;
        for (Block b : blocks) {
            if (b instanceof Table t) {
                n += t.rows().size();
            }
        }
        return n;
    }
}
