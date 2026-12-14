package com.garbigo.ai.doc;

import com.garbigo.ai.doc.DocSpec.Block;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Writes an Excel workbook by hand. Each table becomes its own sheet with a styled header, banded rows, a frozen
 * header, filters, real numbers (so they sum and sort) and a totals row. Everything that is not a table lands on an
 * Overview sheet, and charts get a sheet with their numbers and a picture of the chart.
 */
final class XlsxRenderer {

    private static final String NS = "xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" "
            + "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"";

    private final DocSpec spec;
    private final Design d;
    private final Design light;

    // style registry
    private final List<String> fonts = new ArrayList<>();
    private final List<String> fills = new ArrayList<>();
    private final List<String> borders = new ArrayList<>();
    private final List<String> numFmts = new ArrayList<>();
    private final Map<String, Integer> xfs = new LinkedHashMap<>();
    private final List<String> xfXml = new ArrayList<>();

    private final List<Sheet> sheets = new ArrayList<>();
    private final Set<String> names = new LinkedHashSet<>();
    private final List<byte[]> images = new ArrayList<>();

    private static final class Sheet {
        String name;
        final StringBuilder rows = new StringBuilder();
        final List<Double> widths = new ArrayList<>();
        int freezeRow = 0;
        String filter;
        final List<String> merges = new ArrayList<>();
        boolean landscape;
        int printTitleRow = 0;
        int image = 0;
        int imageCol;
        int imageRow;
        int imageWidthPx;
        int imageHeightPx;
        String tab;
        int maxRow;
    }

    private XlsxRenderer(DocSpec spec, Design design) {
        this.spec = spec;
        this.d = design.light();
        this.light = d;
        fonts.add(font(false, 10, hex(d.ink())));
        fonts.add(font(true, 10, hex(d.ink())));
        fills.add("<fill><patternFill patternType=\"none\"/></fill>");
        fills.add("<fill><patternFill patternType=\"gray125\"/></fill>");
        borders.add("<border><left/><right/><top/><bottom/><diagonal/></border>");
        xf(0, 0, 0, 0, null, false);
    }

    static byte[] render(DocSpec spec, Design design) {
        return new XlsxRenderer(spec, design).build();
    }

    // build

    private byte[] build() {
        boolean overview = false;
        for (Block b : spec.blocks()) {
            if (!(b instanceof DocSpec.Table) && !(b instanceof DocSpec.Chart)
                    && !(b instanceof DocSpec.PageBreak) && !(b instanceof DocSpec.Divider)) {
                overview = true;
                break;
            }
        }
        boolean hasTable = false;
        for (Block b : spec.blocks()) {
            if (b instanceof DocSpec.Table || b instanceof DocSpec.Chart) {
                hasTable = true;
            }
        }
        int n = 1;
        String lastHeading = "";
        for (Block b : spec.blocks()) {
            if (b instanceof DocSpec.Heading h) {
                lastHeading = h.text();
            } else if (b instanceof DocSpec.Table t) {
                tableSheet(t, n++, lastHeading);
                lastHeading = "";
            } else if (b instanceof DocSpec.Chart c) {
                chartSheet(c, n++);
                lastHeading = "";
            }
        }
        if (overview || !hasTable || sheets.isEmpty()) {
            List<String> others = new ArrayList<>();
            for (Sheet x : sheets) {
                others.add(x.name);
            }
            overviewSheet(others);
            sheets.add(0, sheets.remove(sheets.size() - 1));
        }

        Xml.Zip zip = new Xml.Zip();
        StringBuilder ct = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
                + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                + "<Default Extension=\"png\" ContentType=\"image/png\"/>"
                + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"
                + "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>"
                + "<Override PartName=\"/docProps/core.xml\" ContentType=\"application/vnd.openxmlformats-package.core-properties+xml\"/>");
        for (int i = 0; i < sheets.size(); i++) {
            ct.append("<Override PartName=\"/xl/worksheets/sheet").append(i + 1)
                    .append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>");
            if (sheets.get(i).image > 0) {
                ct.append("<Override PartName=\"/xl/drawings/drawing").append(i + 1)
                        .append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.drawing+xml\"/>");
            }
        }
        ct.append("</Types>");
        zip.add("[Content_Types].xml", ct.toString());
        zip.add("_rels/.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>"
                + "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties\" Target=\"docProps/core.xml\"/>"
                + "</Relationships>");
        zip.add("docProps/core.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
                + "<cp:coreProperties xmlns:cp=\"http://schemas.openxmlformats.org/package/2006/metadata/core-properties\" "
                + "xmlns:dc=\"http://purl.org/dc/elements/1.1/\" xmlns:dcterms=\"http://purl.org/dc/terms/\" "
                + "xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"><dc:title>" + Xml.esc(spec.title()) + "</dc:title><dc:creator>"
                + Xml.esc(spec.author().isEmpty() ? d.brand() : spec.author()) + "</dc:creator><dcterms:created xsi:type=\"dcterms:W3CDTF\">"
                + Instant.now().toString().replaceAll("\\.\\d+Z", "Z") + "</dcterms:created></cp:coreProperties>");

        StringBuilder wb = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n<workbook " + NS
                + "><bookViews><workbookView xWindow=\"0\" yWindow=\"0\" windowWidth=\"24000\" windowHeight=\"12000\"/></bookViews><sheets>");
        StringBuilder rels = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">");
        StringBuilder defined = new StringBuilder();
        for (int i = 0; i < sheets.size(); i++) {
            Sheet s = sheets.get(i);
            wb.append("<sheet name=\"").append(Xml.esc(s.name)).append("\" sheetId=\"").append(i + 1).append("\" r:id=\"rId").append(i + 1).append("\"/>");
            rels.append("<Relationship Id=\"rId").append(i + 1)
                    .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet")
                    .append(i + 1).append(".xml\"/>");
            if (s.printTitleRow > 0) {
                defined.append("<definedName name=\"_xlnm.Print_Titles\" localSheetId=\"").append(i).append("\">'")
                        .append(Xml.esc(s.name).replace("'", "''")).append("'!$").append(s.printTitleRow).append(":$").append(s.printTitleRow).append("</definedName>");
            }
            zip.add("xl/worksheets/sheet" + (i + 1) + ".xml", sheetXml(s, i + 1));
            if (s.image > 0) {
                zip.add("xl/worksheets/_rels/sheet" + (i + 1) + ".xml.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
                        + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" "
                        + "Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/drawing\" Target=\"../drawings/drawing" + (i + 1) + ".xml\"/></Relationships>");
                zip.add("xl/drawings/drawing" + (i + 1) + ".xml", drawingXml(s));
                zip.add("xl/drawings/_rels/drawing" + (i + 1) + ".xml.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
                        + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" "
                        + "Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/image\" Target=\"../media/image" + s.image + ".png\"/></Relationships>");
            }
        }
        wb.append("</sheets>");
        if (defined.length() > 0) {
            wb.append("<definedNames>").append(defined).append("</definedNames>");
        }
        wb.append("</workbook>");
        int sid = sheets.size() + 1;
        rels.append("<Relationship Id=\"rId").append(sid)
                .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/></Relationships>");
        zip.add("xl/workbook.xml", wb.toString());
        zip.add("xl/_rels/workbook.xml.rels", rels.toString());
        zip.add("xl/styles.xml", stylesXml());
        for (int i = 0; i < images.size(); i++) {
            zip.add("xl/media/image" + (i + 1) + ".png", images.get(i));
        }
        return zip.finish();
    }

    // sheets

    private void overviewSheet(List<String> others) {
        Sheet s = newSheet("Overview");
        s.tab = hex(d.accent());
        s.widths.add(26.0);
        s.widths.add(22.0);
        s.widths.add(22.0);
        s.widths.add(22.0);
        s.widths.add(22.0);
        s.widths.add(22.0);
        int title = xf(font(true, 18, hex(d.accent())), 0, 0, 0, "left", false);
        int sub = xf(font(false, 11, hex(d.muted())), 0, 0, 0, "left", false);
        int h1 = xf(font(true, 13, hex(d.ink())), 0, border("bottom", hex(d.accent()), "medium"), 0, "left", false);
        int h2 = xf(font(true, 11, hex(d.ink())), 0, 0, 0, "left", false);
        int body = xf(0, 0, 0, 0, "left", true);
        int label = xf(font(false, 10, hex(d.muted())), 0, 0, 0, "left", false);
        int value = xf(font(true, 10, hex(d.ink())), 0, 0, 0, "left", true);
        int bigValue = xf(font(true, 16, hex(d.accent())), fill(hex(d.tint())), 0, 0, "left", false);
        int metricLabel = xf(font(true, 8, hex(d.muted())), fill(hex(d.tint())), 0, 0, "left", false);
        int metricNote = xf(font(false, 8, hex(d.muted())), fill(hex(d.tint())), 0, 0, "left", true);
        int row = 1;
        row = put(s, row, new Cell(1, spec.title(), title));
        if (!spec.subtitle().isEmpty()) {
            row = put(s, row, new Cell(1, spec.subtitle(), sub));
        }
        row = put(s, row, new Cell(1, spec.date() + (spec.author().isEmpty() ? "" : "   Prepared by " + spec.author()) + "   " + d.brand(), sub));
        row++;
        List<Block> all = spec.blocks();
        for (int bi = 0; bi < all.size(); bi++) {
            Block b = all.get(bi);
            switch (b) {
                case DocSpec.Heading h -> {
                    Block next = bi + 1 < all.size() ? all.get(bi + 1) : null;
                    if (next instanceof DocSpec.Table || next instanceof DocSpec.Chart) {
                        break; // the heading names a sheet of its own
                    }
                    row++;
                    row = put(s, row, new Cell(1, h.text(), h.level() == 1 ? h1 : h2), new Cell(2, "", h.level() == 1 ? h1 : h2), new Cell(3, "", h.level() == 1 ? h1 : h2),
                            new Cell(4, "", h.level() == 1 ? h1 : h2), new Cell(5, "", h.level() == 1 ? h1 : h2), new Cell(6, "", h.level() == 1 ? h1 : h2));
                }
                case DocSpec.Para p -> row = mergedText(s, row, p.text().replace("**", ""), body);
                case DocSpec.Bullets l -> {
                    int i = 1;
                    for (String item : l.items()) {
                        row = mergedText(s, row, (l.ordered() ? (i++) + ".  " : "•  ") + item.replace("**", ""), body);
                    }
                }
                case DocSpec.Metrics m -> {
                    int per = 5;
                    List<DocSpec.Metric> items = m.items();
                    for (int i = 0; i < items.size(); i += per) {
                        List<Cell> l1 = new ArrayList<>();
                        List<Cell> l2 = new ArrayList<>();
                        List<Cell> l3 = new ArrayList<>();
                        for (int j = 0; j < per && i + j < items.size(); j++) {
                            DocSpec.Metric it = items.get(i + j);
                            l1.add(new Cell(1 + j, it.label().toUpperCase(Locale.ROOT), metricLabel));
                            l2.add(textOrNumber(1 + j, it.value(), bigValue));
                            l3.add(new Cell(1 + j, it.note(), metricNote));
                        }
                        row = put(s, row, l1.toArray(new Cell[0]));
                        row = put(s, row, 30, l2.toArray(new Cell[0]));
                        row = put(s, row, l3.toArray(new Cell[0]));
                        row++;
                    }
                }
                case DocSpec.Callout c -> {
                    int tone = switch (c.tone()) {
                        case "success" -> 0x15803D;
                        case "warning" -> 0xB45309;
                        case "danger" -> 0xB91C1C;
                        default -> 0x2563EB;
                    };
                    int tint = fill(hex(Design.mix(tone, 0xFFFFFF, 0.91)));
                    int bd = border("left", hex(tone), "thick");
                    int ts = xf(font(true, 10, hex(tone)), tint, bd, 0, "left", false);
                    int tx = xf(font(false, 10, hex(d.ink())), tint, 0, 0, "left", true);
                    if (!c.title().isEmpty()) {
                        row = put(s, row, new Cell(1, c.title(), ts));
                    }
                    row = mergedText(s, row, c.text().replace("**", ""), tx);
                    row++;
                }
                case DocSpec.Quote q -> {
                    int qs = xf(font(false, 11, hex(d.ink())), 0, border("left", hex(d.accent()), "thick"), 0, "left", true);
                    row = mergedText(s, row, q.text() + (q.by().isEmpty() ? "" : "  — " + q.by()), qs);
                    row++;
                }
                case DocSpec.Pairs p -> {
                    if (!p.title().isEmpty()) {
                        row = put(s, row, new Cell(1, p.title(), h2));
                    }
                    for (DocSpec.Pair pair : p.items()) {
                        row = put(s, row, new Cell(1, pair.label(), label), textOrNumber(2, pair.value(), value));
                    }
                    row++;
                }
                default -> {
                }
            }
        }
        if (!others.isEmpty()) {
            row++;
            row = put(s, row, new Cell(1, "Sheets in this workbook", h1), new Cell(2, "", h1), new Cell(3, "", h1), new Cell(4, "", h1), new Cell(5, "", h1), new Cell(6, "", h1));
            for (String name : others) {
                row = put(s, row, new Cell(1, name, body));
            }
        }
        s.maxRow = row;
    }

    private int mergedText(Sheet s, int row, String text, int style) {
        double chars = 22.0 * 5 + 26.0;
        int lines = 0;
        for (String part : text.split("\n", -1)) {
            lines += Math.max(1, (int) Math.ceil(part.length() * 1.1 / chars));
        }
        s.merges.add("A" + row + ":F" + row);
        return put(s, row, Math.max(15, 14.5 * lines), new Cell(1, text, style),
                new Cell(2, "", style), new Cell(3, "", style), new Cell(4, "", style), new Cell(5, "", style), new Cell(6, "", style));
    }

    private void tableSheet(DocSpec.Table t, int n, String heading) {
        Sheet s = newSheet(!t.title().isEmpty() ? t.title() : !heading.isEmpty() ? heading : "Table " + n);
        s.tab = hex(d.accent());
        int cols = t.columns().size();
        int title = xf(font(true, 15, hex(d.accent())), 0, 0, 0, "left", false);
        int sub = xf(font(false, 9, hex(d.muted())), 0, 0, 0, "left", false);
        int row = 1;
        row = put(s, row, 24, new Cell(1, !t.title().isEmpty() ? t.title() : !heading.isEmpty() ? heading : spec.title(), title));
        row = put(s, row, new Cell(1, spec.title() + "   " + spec.date() + "   " + d.brand(), sub));
        row++;
        int headerRow = row;
        boolean ruled = Design.RULED.equals(d.tableLook());
        boolean grid = Design.GRID.equals(d.tableLook());
        String headFill = ruled ? null : hex(d.accent());
        String headInk = ruled ? hex(d.ink()) : hex(d.onAccent());
        int rule = border(grid ? "all" : "bottom", hex(d.rule()), "thin");
        int headBorder = ruled ? border("bottom", hex(d.accent()), "medium") : 0;
        List<Cell> head = new ArrayList<>();
        for (int c = 0; c < cols; c++) {
            head.add(new Cell(c + 1, t.columns().get(c), xf(font(true, 10, headInk), headFill == null ? 0 : fill(headFill), headBorder, 0, t.align().get(c), true)));
        }
        row = put(s, row, 26, head.toArray(new Cell[0]));
        int dataStart = row;
        double[] longest = new double[cols];
        for (int c = 0; c < cols; c++) {
            longest[c] = t.columns().get(c).length() + 3;
        }
        int i = 0;
        for (List<String> r : t.rows()) {
            boolean zebra = d.zebra() && i % 2 == 1;
            List<Cell> cells = new ArrayList<>();
            for (int c = 0; c < cols; c++) {
                String v = r.get(c);
                longest[c] = Math.max(longest[c], Math.min(v.length(), 60));
                cells.add(typed(c + 1, v, t.align().get(c), zebra ? fill(hex(d.tint())) : 0, rule, false));
            }
            row = put(s, row, cells.toArray(new Cell[0]));
            i++;
        }
        if (!t.totals().isEmpty()) {
            List<Cell> cells = new ArrayList<>();
            for (int c = 0; c < cols; c++) {
                cells.add(typed(c + 1, t.totals().get(c), t.align().get(c), fill(hex(d.tint())), border("top", hex(d.accent()), "medium"), true));
                longest[c] = Math.max(longest[c], Math.min(t.totals().get(c).length(), 60));
            }
            row = put(s, row, cells.toArray(new Cell[0]));
        }
        for (int c = 0; c < cols; c++) {
            s.widths.add(Math.max(9.0, Math.min(longest[c] * 1.15 + 2, 52.0)));
        }
        s.freezeRow = headerRow;
        if (!t.rows().isEmpty()) {
            s.filter = "A" + headerRow + ":" + colName(cols) + (dataStart + t.rows().size() - 1);
        }
        s.printTitleRow = headerRow;
        s.landscape = cols > 6;
        s.maxRow = row;
    }

    private void chartSheet(DocSpec.Chart c, int n) {
        Sheet s = newSheet(c.title().isEmpty() ? "Chart " + n : c.title());
        s.tab = hex(d.accent());
        int title = xf(font(true, 15, hex(d.accent())), 0, 0, 0, "left", false);
        int sub = xf(font(false, 9, hex(d.muted())), 0, 0, 0, "left", false);
        int head = xf(font(true, 10, hex(d.onAccent())), fill(hex(d.accent())), 0, 0, "left", true);
        int headR = xf(font(true, 10, hex(d.onAccent())), fill(hex(d.accent())), 0, 0, "right", true);
        int row = 1;
        row = put(s, row, 24, new Cell(1, c.title().isEmpty() ? "Chart" : c.title(), title));
        row = put(s, row, new Cell(1, spec.title() + "   " + spec.date() + "   " + c.kind() + " chart" + (c.unit().isEmpty() ? "" : "   unit " + c.unit()), sub));
        row++;
        List<Cell> hc = new ArrayList<>();
        hc.add(new Cell(1, "", head));
        for (int k = 0; k < c.series().size(); k++) {
            hc.add(new Cell(2 + k, c.series().get(k).name(), headR));
        }
        row = put(s, row, 22, hc.toArray(new Cell[0]));
        int rule = border("bottom", hex(d.rule()), "thin");
        for (int i = 0; i < c.labels().size(); i++) {
            List<Cell> cells = new ArrayList<>();
            boolean zebra = d.zebra() && i % 2 == 1;
            int fl = zebra ? fill(hex(d.tint())) : 0;
            cells.add(new Cell(1, c.labels().get(i), xf(0, fl, rule, 0, "left", false)));
            for (int k = 0; k < c.series().size(); k++) {
                List<Double> vs = c.series().get(k).values();
                double v = i < vs.size() ? vs.get(i) : 0;
                boolean whole = v == Math.rint(v);
                cells.add(new Cell(2 + k, v, xf(0, fl, rule, whole ? 3 : 4, "right", false), true));
            }
            row = put(s, row, cells.toArray(new Cell[0]));
        }
        s.widths.add(26.0);
        for (int k = 0; k < c.series().size(); k++) {
            s.widths.add(16.0);
        }
        s.maxRow = row;
        if (AwtSupport.available()) {
            byte[] png = chartPng(c);
            if (png != null) {
                images.add(png);
                s.image = images.size();
                s.imageCol = c.series().size() + 2;
                s.imageRow = 3;
                s.imageWidthPx = 640;
                s.imageHeightPx = c.kind().equals("pie") || c.kind().equals("donut") ? 330 : 340;
            }
        }
    }

    private byte[] chartPng(DocSpec.Chart c) {
        try {
            AwtSupport.Metrics metrics = new AwtSupport.Metrics();
            double w = 480, h = c.kind().equals("pie") || c.kind().equals("donut") ? 248 : 255;
            List<Cmd> cmds = Layouter.chartOnly(c, w, h, light, metrics);
            double scale = 2.2;
            BufferedImage img = new BufferedImage((int) Math.round(w * scale), (int) Math.round(h * scale), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            try {
                AwtSupport.quality(g);
                g.setColor(java.awt.Color.WHITE);
                g.fillRect(0, 0, img.getWidth(), img.getHeight());
                g.scale(scale, scale);
                ImageRenderer.paint(g, cmds, metrics);
            } finally {
                g.dispose();
            }
            return ImageRenderer.png(img);
        } catch (Throwable e) {
            return null;
        }
    }

    private Sheet newSheet(String wanted) {
        String base = wanted.replaceAll("[\\[\\]:*?/\\\\]", " ").replaceAll("\\s+", " ").strip();
        if (base.isEmpty()) {
            base = "Sheet";
        }
        if (base.length() > 28) {
            String noParens = base.replaceAll("\\s*\\([^)]*\\)", "").strip();
            if (!noParens.isEmpty()) {
                base = noParens;
            }
        }
        if (base.length() > 28) {
            int cut = base.lastIndexOf(' ', 28);
            base = (cut >= 12 ? base.substring(0, cut) : base.substring(0, 28)).strip();
            base = base.replaceAll("(?i)\\s+(by|of|the|and|per|for|to|in|with|a)$", "").strip();
        }
        String name = base;
        int k = 2;
        while (!names.add(name.toLowerCase(Locale.ROOT))) {
            name = base + " " + k++;
        }
        Sheet s = new Sheet();
        s.name = name;
        sheets.add(s);
        return s;
    }

    // cells

    private record Cell(int col, String text, double number, boolean isNumber, int style) {
        Cell(int col, String text, int style) {
            this(col, text, 0, false, style);
        }

        Cell(int col, double number, int style, boolean marker) {
            this(col, "", number, true, style);
        }
    }

    private Cell textOrNumber(int col, String v, int style) {
        return new Cell(col, v, style);
    }

    /** Numbers become real numbers; ids, phone numbers, codes with leading zeros or signs stay text. */
    private Cell typed(int col, String v, String align, int fill, int border, boolean bold) {
        Double num = numeric(v);
        int font = bold ? 1 : 0;
        if (num != null) {
            boolean pct = v.strip().endsWith("%");
            String body = v.strip().replace(",", "").replace("%", "");
            int decimals = body.contains(".") ? body.length() - body.indexOf('.') - 1 : 0;
            boolean commas = v.contains(",");
            String fmt;
            double value = num;
            if (pct) {
                fmt = decimals == 0 ? "0%" : "0." + "0".repeat(Math.min(decimals, 4)) + "%";
                value = num / 100.0;
            } else if (decimals == 0) {
                fmt = commas || Math.abs(num) >= 10000 ? "#,##0" : "0";
            } else {
                fmt = (commas || Math.abs(num) >= 10000 ? "#,##0." : "0.") + "0".repeat(Math.min(decimals, 6));
            }
            return new Cell(col, "", value, true, xf(font, fill, border, numFmtId(fmt), "right", false));
        }
        boolean wrap = v.length() > 40 || v.contains("\n");
        return new Cell(col, v, xf(font, fill, border, 0, align, wrap));
    }

    private static Double numeric(String v) {
        if (v == null) {
            return null;
        }
        String s = v.strip();
        if (s.isEmpty() || s.startsWith("+") || s.matches("0\\d+.*") || s.length() > 18) {
            return null;
        }
        if (!s.matches("-?\\d{1,3}(,\\d{3})*(\\.\\d+)?%?|-?\\d+(\\.\\d+)?%?")) {
            return null;
        }
        if (s.matches("-?\\d{10,}")) {
            return null; // phone numbers, receipt ids
        }
        try {
            return Double.parseDouble(s.replace(",", "").replace("%", ""));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private int put(Sheet s, int row, Cell... cells) {
        return put(s, row, -1, cells);
    }

    private int put(Sheet s, int row, double height, Cell... cells) {
        s.rows.append("<row r=\"").append(row).append('"');
        if (height > 0) {
            s.rows.append(" ht=\"").append(String.format(Locale.ROOT, "%.1f", height)).append("\" customHeight=\"1\"");
        }
        s.rows.append('>');
        for (Cell c : cells) {
            String ref = colName(c.col()) + row;
            if (c.isNumber()) {
                s.rows.append("<c r=\"").append(ref).append("\" s=\"").append(c.style()).append("\"><v>")
                        .append(c.number() == Math.rint(c.number()) && Math.abs(c.number()) < 1e15 ? String.valueOf((long) c.number()) : String.valueOf(c.number()))
                        .append("</v></c>");
            } else if (c.text().isEmpty()) {
                s.rows.append("<c r=\"").append(ref).append("\" s=\"").append(c.style()).append("\"/>");
            } else {
                s.rows.append("<c r=\"").append(ref).append("\" s=\"").append(c.style()).append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                        .append(Xml.esc(c.text())).append("</t></is></c>");
            }
        }
        s.rows.append("</row>");
        return row + 1;
    }

    // sheet part

    private String sheetXml(Sheet s, int index) {
        StringBuilder sb = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n<worksheet " + NS + ">");
        sb.append("<sheetPr>");
        if (s.tab != null) {
            sb.append("<tabColor rgb=\"FF").append(s.tab).append("\"/>");
        }
        sb.append("<pageSetUpPr fitToPage=\"1\"/></sheetPr>");
        sb.append("<dimension ref=\"A1:").append(colName(Math.max(1, s.widths.size()))).append(Math.max(1, s.maxRow)).append("\"/>");
        sb.append("<sheetViews><sheetView showGridLines=\"0\" workbookViewId=\"0\"").append(index == 1 ? " tabSelected=\"1\"" : "").append(">");
        if (s.freezeRow > 0) {
            sb.append("<pane ySplit=\"").append(s.freezeRow).append("\" topLeftCell=\"A").append(s.freezeRow + 1)
                    .append("\" activePane=\"bottomLeft\" state=\"frozen\"/><selection pane=\"bottomLeft\" activeCell=\"A").append(s.freezeRow + 1)
                    .append("\" sqref=\"A").append(s.freezeRow + 1).append("\"/>");
        }
        sb.append("</sheetView></sheetViews><sheetFormatPr defaultRowHeight=\"15\"/>");
        if (!s.widths.isEmpty()) {
            sb.append("<cols>");
            for (int i = 0; i < s.widths.size(); i++) {
                sb.append("<col min=\"").append(i + 1).append("\" max=\"").append(i + 1).append("\" width=\"")
                        .append(String.format(Locale.ROOT, "%.2f", s.widths.get(i))).append("\" customWidth=\"1\"/>");
            }
            sb.append("</cols>");
        }
        sb.append("<sheetData>").append(s.rows).append("</sheetData>");
        if (s.filter != null) {
            sb.append("<autoFilter ref=\"").append(s.filter).append("\"/>");
        }
        if (!s.merges.isEmpty()) {
            sb.append("<mergeCells count=\"").append(s.merges.size()).append("\">");
            for (String m : s.merges) {
                sb.append("<mergeCell ref=\"").append(m).append("\"/>");
            }
            sb.append("</mergeCells>");
        }
        sb.append("<pageMargins left=\"0.5\" right=\"0.5\" top=\"0.7\" bottom=\"0.7\" header=\"0.3\" footer=\"0.3\"/>");
        sb.append("<pageSetup paperSize=\"9\" orientation=\"").append(s.landscape ? "landscape" : "portrait").append("\" fitToWidth=\"1\" fitToHeight=\"0\"/>");
        sb.append("<headerFooter><oddFooter>&amp;L").append(Xml.esc(d.brand())).append("&amp;RPage &amp;P of &amp;N</oddFooter></headerFooter>");
        if (s.image > 0) {
            sb.append("<drawing r:id=\"rId1\"/>");
        }
        return sb.append("</worksheet>").toString();
    }

    private String drawingXml(Sheet s) {
        long cx = s.imageWidthPx * 9525L;
        long cy = s.imageHeightPx * 9525L;
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
                + "<xdr:wsDr xmlns:xdr=\"http://schemas.openxmlformats.org/drawingml/2006/spreadsheetDrawing\" xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\">"
                + "<xdr:oneCellAnchor><xdr:from><xdr:col>" + s.imageCol + "</xdr:col><xdr:colOff>0</xdr:colOff><xdr:row>" + (s.imageRow - 1)
                + "</xdr:row><xdr:rowOff>0</xdr:rowOff></xdr:from><xdr:ext cx=\"" + cx + "\" cy=\"" + cy + "\"/>"
                + "<xdr:pic><xdr:nvPicPr><xdr:cNvPr id=\"2\" name=\"Chart\" descr=\"" + Xml.esc(s.name) + "\"/><xdr:cNvPicPr><a:picLocks noChangeAspect=\"1\"/></xdr:cNvPicPr></xdr:nvPicPr>"
                + "<xdr:blipFill><a:blip xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\" r:embed=\"rId1\"/><a:stretch><a:fillRect/></a:stretch></xdr:blipFill>"
                + "<xdr:spPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"" + cx + "\" cy=\"" + cy + "\"/></a:xfrm><a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></xdr:spPr></xdr:pic>"
                + "<xdr:clientData/></xdr:oneCellAnchor></xdr:wsDr>";
    }

    // styles

    private String fontFace() {
        return switch (d.font()) {
            case "serif" -> "Times New Roman";
            case "mono" -> "Courier New";
            default -> "Calibri";
        };
    }

    private String font(boolean bold, int size, String color) {
        return "<font>" + (bold ? "<b/>" : "") + "<sz val=\"" + size + "\"/><color rgb=\"FF" + color + "\"/><name val=\"" + fontFace() + "\"/></font>";
    }

    private int font(String xml) {
        int i = fonts.indexOf(xml);
        if (i < 0) {
            fonts.add(xml);
            i = fonts.size() - 1;
        }
        return i;
    }

    private int xf(String fontXml, int fill, int border, int numFmt, String align, boolean wrap) {
        return xf(font(fontXml), fill, border, numFmt, align, wrap);
    }

    private int xf(int fontId, int fill, int border, int numFmt, String align, boolean wrap) {
        String key = fontId + "|" + fill + "|" + border + "|" + numFmt + "|" + align + "|" + wrap;
        Integer got = xfs.get(key);
        if (got != null) {
            return got;
        }
        String h = align == null ? "left" : align;
        xfXml.add("<xf numFmtId=\"" + numFmt + "\" fontId=\"" + fontId + "\" fillId=\"" + fill + "\" borderId=\"" + border
                + "\" xfId=\"0\" applyNumberFormat=\"1\" applyFont=\"1\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\">"
                + "<alignment horizontal=\"" + h + "\" vertical=\"center\"" + (wrap ? " wrapText=\"1\"" : "") + "/></xf>");
        xfs.put(key, xfXml.size() - 1);
        return xfXml.size() - 1;
    }

    private int fill(String rgb) {
        String xml = "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF" + rgb + "\"/><bgColor indexed=\"64\"/></patternFill></fill>";
        int i = fills.indexOf(xml);
        if (i < 0) {
            fills.add(xml);
            i = fills.size() - 1;
        }
        return i;
    }

    private int border(String side, String rgb, String style) {
        String edge = "style=\"" + style + "\"><color rgb=\"FF" + rgb + "\"/>";
        String l = "<left/>", r = "<right/>", t = "<top/>", b = "<bottom/>";
        switch (side) {
            case "all" -> {
                l = "<left " + edge + "</left>";
                r = "<right " + edge + "</right>";
                t = "<top " + edge + "</top>";
                b = "<bottom " + edge + "</bottom>";
            }
            case "left" -> l = "<left " + edge + "</left>";
            case "top" -> t = "<top " + edge + "</top>";
            default -> b = "<bottom " + edge + "</bottom>";
        }
        String xml = "<border>" + l + r + t + b + "<diagonal/></border>";
        int i = borders.indexOf(xml);
        if (i < 0) {
            borders.add(xml);
            i = borders.size() - 1;
        }
        return i;
    }

    /** 0 general, 3 #,##0, 4 #,##0.00 are built in. Anything else is a custom format from 164. */
    private int numFmtId(String code) {
        switch (code) {
            case "0":
                return 1;
            case "#,##0":
                return 3;
            case "#,##0.00":
                return 4;
            case "0%":
                return 9;
            case "0.00%":
                return 10;
            default:
                break;
        }
        int i = numFmts.indexOf(code);
        if (i < 0) {
            numFmts.add(code);
            i = numFmts.size() - 1;
        }
        return 164 + i;
    }

    private String stylesXml() {
        StringBuilder sb = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n<styleSheet " + NS + ">");
        if (!numFmts.isEmpty()) {
            sb.append("<numFmts count=\"").append(numFmts.size()).append("\">");
            for (int i = 0; i < numFmts.size(); i++) {
                sb.append("<numFmt numFmtId=\"").append(164 + i).append("\" formatCode=\"").append(Xml.esc(numFmts.get(i))).append("\"/>");
            }
            sb.append("</numFmts>");
        }
        sb.append("<fonts count=\"").append(fonts.size()).append("\">");
        fonts.forEach(sb::append);
        sb.append("</fonts><fills count=\"").append(fills.size()).append("\">");
        fills.forEach(sb::append);
        sb.append("</fills><borders count=\"").append(borders.size()).append("\">");
        borders.forEach(sb::append);
        sb.append("</borders><cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs><cellXfs count=\"")
                .append(xfXml.size()).append("\">");
        xfXml.forEach(sb::append);
        sb.append("</cellXfs><cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles></styleSheet>");
        return sb.toString();
    }

    private static String colName(int col) {
        StringBuilder sb = new StringBuilder();
        int n = col;
        while (n > 0) {
            int rem = (n - 1) % 26;
            sb.insert(0, (char) ('A' + rem));
            n = (n - 1) / 26;
        }
        return sb.toString();
    }

    private static String hex(int rgb) {
        return String.format(Locale.ROOT, "%06X", rgb & 0xFFFFFF);
    }
}
