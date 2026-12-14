package com.garbigo.ai.doc;

import com.garbigo.ai.doc.DocSpec.Block;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Writes a Word document by hand: real headings, real tables, repeating header rows, page numbers. Charts are pictures
 * when the server can draw them, and a table of their numbers when it cannot.
 */
final class DocxRenderer {

    private static final String NS = "xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\" "
            + "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\" "
            + "xmlns:wp=\"http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing\" "
            + "xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" "
            + "xmlns:pic=\"http://schemas.openxmlformats.org/drawingml/2006/picture\"";

    private final DocSpec spec;
    private final Design d;
    private final Design light;
    private final StringBuilder body = new StringBuilder(32768);
    private final List<byte[]> images = new ArrayList<>();
    private final int pageTwips;
    private final int contentTwips;
    private int drawingId = 1;

    private DocxRenderer(DocSpec spec, Design design) {
        this.spec = spec;
        this.d = design;
        this.light = design.light();
        this.pageTwips = design.landscape() ? 16838 : 11906;
        this.contentTwips = pageTwips - 2 * 1134;
    }

    static byte[] render(DocSpec spec, Design design) {
        return new DocxRenderer(spec, design.light()).build();
    }

    private byte[] build() {
        titleBlock();
        for (Block b : spec.blocks()) {
            block(b);
        }
        Xml.Zip zip = new Xml.Zip();
        zip.add("[Content_Types].xml", contentTypes());
        zip.add("_rels/.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/>"
                + "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties\" Target=\"docProps/core.xml\"/>"
                + "</Relationships>");
        zip.add("docProps/core.xml", core());
        zip.add("word/document.xml", document());
        zip.add("word/styles.xml", styles());
        zip.add("word/header1.xml", header());
        zip.add("word/footer1.xml", footer());
        zip.add("word/_rels/document.xml.rels", rels());
        for (int i = 0; i < images.size(); i++) {
            zip.add("word/media/chart" + (i + 1) + ".png", images.get(i));
        }
        return zip.finish();
    }

    // package parts

    private String contentTypes() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
                + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                + "<Default Extension=\"png\" ContentType=\"image/png\"/>"
                + "<Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>"
                + "<Override PartName=\"/word/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml\"/>"
                + "<Override PartName=\"/word/header1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.header+xml\"/>"
                + "<Override PartName=\"/word/footer1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.footer+xml\"/>"
                + "<Override PartName=\"/docProps/core.xml\" ContentType=\"application/vnd.openxmlformats-package.core-properties+xml\"/>"
                + "</Types>";
    }

    private String core() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
                + "<cp:coreProperties xmlns:cp=\"http://schemas.openxmlformats.org/package/2006/metadata/core-properties\" "
                + "xmlns:dc=\"http://purl.org/dc/elements/1.1/\" xmlns:dcterms=\"http://purl.org/dc/terms/\" "
                + "xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\">"
                + "<dc:title>" + Xml.esc(spec.title()) + "</dc:title>"
                + "<dc:creator>" + Xml.esc(spec.author().isEmpty() ? d.brand() : spec.author()) + "</dc:creator>"
                + "<dcterms:created xsi:type=\"dcterms:W3CDTF\">" + Instant.now().toString().replaceAll("\\.\\d+Z", "Z") + "</dcterms:created>"
                + "</cp:coreProperties>";
    }

    private String rels() {
        StringBuilder sb = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rIdStyles\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>"
                + "<Relationship Id=\"rIdHeader\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/header\" Target=\"header1.xml\"/>"
                + "<Relationship Id=\"rIdFooter\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/footer\" Target=\"footer1.xml\"/>");
        for (int i = 0; i < images.size(); i++) {
            sb.append("<Relationship Id=\"rIdImg").append(i + 1)
                    .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/image\" Target=\"media/chart")
                    .append(i + 1).append(".png\"/>");
        }
        return sb.append("</Relationships>").toString();
    }

    private String fontName() {
        return switch (d.font()) {
            case "serif" -> "Times New Roman";
            case "mono" -> "Courier New";
            default -> "Arial";
        };
    }

    private String styles() {
        String f = fontName();
        String accent = hex(d.accent());
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n<w:styles xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">"
                + "<w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:ascii=\"" + f + "\" w:hAnsi=\"" + f + "\" w:cs=\"" + f + "\" w:eastAsia=\"" + f
                + "\"/><w:color w:val=\"" + hex(d.ink()) + "\"/><w:sz w:val=\"20\"/><w:szCs w:val=\"20\"/><w:lang w:val=\"en-GB\"/></w:rPr></w:rPrDefault>"
                + "<w:pPrDefault><w:pPr><w:spacing w:after=\"120\" w:line=\"288\" w:lineRule=\"auto\"/></w:pPr></w:pPrDefault></w:docDefaults>"
                + "<w:style w:type=\"paragraph\" w:default=\"1\" w:styleId=\"Normal\"><w:name w:val=\"Normal\"/><w:qFormat/></w:style>"
                + "<w:style w:type=\"table\" w:default=\"1\" w:styleId=\"TableNormal\"><w:name w:val=\"Normal Table\"/><w:uiPriority w:val=\"99\"/><w:semiHidden/><w:tblPr><w:tblInd w:w=\"0\" w:type=\"dxa\"/><w:tblCellMar><w:top w:w=\"0\" w:type=\"dxa\"/><w:left w:w=\"108\" w:type=\"dxa\"/><w:bottom w:w=\"0\" w:type=\"dxa\"/><w:right w:w=\"108\" w:type=\"dxa\"/></w:tblCellMar></w:tblPr></w:style>"
                + heading("Heading1", "heading 1", 0, 32, accent, 320, 100, true)
                + heading("Heading2", "heading 2", 1, 25, hex(d.ink()), 220, 80, false)
                + heading("Heading3", "heading 3", 2, 21, hex(d.muted()), 160, 60, false)
                + "</w:styles>";
    }

    private String heading(String id, String name, int level, int halfPts, String color, int before, int after, boolean rule) {
        return "<w:style w:type=\"paragraph\" w:styleId=\"" + id + "\"><w:name w:val=\"" + name + "\"/><w:basedOn w:val=\"Normal\"/><w:next w:val=\"Normal\"/><w:qFormat/>"
                + "<w:pPr><w:keepNext/><w:keepLines/><w:spacing w:before=\"" + before + "\" w:after=\"" + after + "\"/>"
                + (rule ? "<w:pBdr><w:bottom w:val=\"single\" w:sz=\"6\" w:space=\"3\" w:color=\"" + hex(d.soft()) + "\"/></w:pBdr>" : "")
                + "<w:outlineLvl w:val=\"" + level + "\"/></w:pPr><w:rPr><w:b/><w:bCs/><w:color w:val=\"" + color + "\"/><w:sz w:val=\""
                + halfPts + "\"/><w:szCs w:val=\"" + halfPts + "\"/></w:rPr></w:style>";
    }

    private String header() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n<w:hdr " + NS + ">"
                + "<w:p><w:pPr><w:pBdr><w:bottom w:val=\"single\" w:sz=\"4\" w:space=\"4\" w:color=\"" + hex(d.rule()) + "\"/></w:pBdr>"
                + "<w:tabs><w:tab w:val=\"right\" w:pos=\"" + contentTwips + "\"/></w:tabs><w:spacing w:after=\"0\"/></w:pPr>"
                + run(d.brand().toUpperCase(Locale.ROOT), true, 15, hex(d.accent()))
                + "<w:r><w:tab/></w:r>" + run(clip(spec.title(), 70), false, 16, hex(d.muted())) + "</w:p></w:hdr>";
    }

    private String footer() {
        String foot = d.footer() == null || d.footer().isBlank() ? d.brand() + " · Generated by Garbigo AI" : d.footer();
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n<w:ftr " + NS + ">"
                + "<w:p><w:pPr><w:pBdr><w:top w:val=\"single\" w:sz=\"4\" w:space=\"4\" w:color=\"" + hex(d.rule()) + "\"/></w:pBdr>"
                + "<w:tabs><w:tab w:val=\"right\" w:pos=\"" + contentTwips + "\"/></w:tabs><w:spacing w:after=\"0\"/></w:pPr>"
                + run(clip(foot, 90), false, 16, hex(d.muted()))
                + (d.pageNumbers() ? "<w:r><w:tab/></w:r>" + run("Page ", false, 16, hex(d.muted()))
                + "<w:fldSimple w:instr=\" PAGE \"><w:r><w:rPr><w:color w:val=\"" + hex(d.muted()) + "\"/><w:sz w:val=\"16\"/></w:rPr><w:t>1</w:t></w:r></w:fldSimple>"
                + run(" of ", false, 16, hex(d.muted()))
                + "<w:fldSimple w:instr=\" NUMPAGES \"><w:r><w:rPr><w:color w:val=\"" + hex(d.muted()) + "\"/><w:sz w:val=\"16\"/></w:rPr><w:t>1</w:t></w:r></w:fldSimple>" : "")
                + "</w:p></w:ftr>";
    }

    private String document() {
        String orient = d.landscape() ? " w:orient=\"landscape\"" : "";
        int w = d.landscape() ? 16838 : 11906;
        int h = d.landscape() ? 11906 : 16838;
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n<w:document " + NS + "><w:body>" + body
                + "<w:sectPr><w:headerReference w:type=\"default\" r:id=\"rIdHeader\"/><w:footerReference w:type=\"default\" r:id=\"rIdFooter\"/>"
                + "<w:footerReference w:type=\"first\" r:id=\"rIdFooter\"/>"
                + "<w:pgSz w:w=\"" + w + "\" w:h=\"" + h + "\"" + orient + "/>"
                + "<w:pgMar w:top=\"1134\" w:right=\"1134\" w:bottom=\"1134\" w:left=\"1134\" w:header=\"567\" w:footer=\"567\" w:gutter=\"0\"/>"
                + "<w:titlePg/></w:sectPr></w:body></w:document>";
    }

    // pieces

    private void titleBlock() {
        String accent = hex(d.accent());
        if (d.cover()) {
            body.append("<w:p><w:pPr><w:spacing w:before=\"3200\" w:after=\"0\"/></w:pPr></w:p>");
            body.append("<w:p><w:pPr><w:spacing w:after=\"120\"/></w:pPr>").append(run(d.brand().toUpperCase(Locale.ROOT), true, 20, accent)).append("</w:p>");
            body.append("<w:p><w:pPr><w:pBdr><w:bottom w:val=\"single\" w:sz=\"36\" w:space=\"10\" w:color=\"").append(accent)
                    .append("\"/></w:pBdr><w:spacing w:after=\"240\"/></w:pPr>").append(run(spec.title(), true, 64, hex(d.ink()))).append("</w:p>");
            if (!spec.subtitle().isEmpty()) {
                body.append("<w:p>").append(run(spec.subtitle(), false, 30, hex(d.muted()))).append("</w:p>");
            }
            body.append("<w:p><w:pPr><w:spacing w:before=\"2400\" w:after=\"0\"/></w:pPr>").append(run(spec.date(), true, 21, hex(d.ink()))).append("</w:p>");
            if (!spec.author().isEmpty()) {
                body.append("<w:p>").append(run("Prepared by " + spec.author(), false, 20, hex(d.muted()))).append("</w:p>");
            }
            body.append("<w:p><w:r><w:br w:type=\"page\"/></w:r></w:p>");
            return;
        }
        switch (d.layout()) {
            case Design.BAND -> {
                String onAccent = hex(d.onAccent());
                body.append("<w:tbl><w:tblPr><w:tblW w:w=\"").append(contentTwips).append("\" w:type=\"dxa\"/><w:tblLayout w:type=\"fixed\"/>"
                        + "<w:tblCellMar><w:top w:w=\"200\" w:type=\"dxa\"/><w:left w:w=\"280\" w:type=\"dxa\"/><w:bottom w:w=\"200\" w:type=\"dxa\"/><w:right w:w=\"280\" w:type=\"dxa\"/></w:tblCellMar></w:tblPr>"
                        + "<w:tblGrid><w:gridCol w:w=\"").append(contentTwips).append("\"/></w:tblGrid><w:tr><w:tc><w:tcPr><w:tcW w:w=\"")
                        .append(contentTwips).append("\" w:type=\"dxa\"/><w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"").append(accent).append("\"/></w:tcPr>");
                body.append("<w:p><w:pPr><w:spacing w:after=\"60\"/></w:pPr>").append(run(d.brand().toUpperCase(Locale.ROOT) + "   ·   " + spec.date(), true, 15, onAccent)).append("</w:p>");
                body.append("<w:p><w:pPr><w:spacing w:after=\"40\"/></w:pPr>").append(run(spec.title(), true, 44, onAccent)).append("</w:p>");
                if (!spec.subtitle().isEmpty()) {
                    body.append("<w:p><w:pPr><w:spacing w:after=\"0\"/></w:pPr>").append(run(spec.subtitle(), false, 21, onAccent)).append("</w:p>");
                }
                body.append("</w:tc></w:tr></w:tbl><w:p><w:pPr><w:spacing w:after=\"120\"/></w:pPr></w:p>");
            }
            case Design.CENTERED -> {
                body.append("<w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:after=\"40\"/></w:pPr>").append(run(d.brand().toUpperCase(Locale.ROOT), true, 15, accent)).append("</w:p>");
                body.append("<w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:after=\"60\"/></w:pPr>").append(run(spec.title(), true, 48, accent)).append("</w:p>");
                if (!spec.subtitle().isEmpty()) {
                    body.append("<w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:after=\"60\"/></w:pPr>").append(run(spec.subtitle(), false, 22, hex(d.muted()))).append("</w:p>");
                }
                body.append("<w:p><w:pPr><w:pBdr><w:top w:val=\"double\" w:sz=\"6\" w:space=\"6\" w:color=\"").append(accent)
                        .append("\"/></w:pBdr><w:jc w:val=\"center\"/><w:spacing w:after=\"240\"/></w:pPr>")
                        .append(run(spec.date() + (spec.author().isEmpty() ? "" : "  ·  " + spec.author()), false, 18, hex(d.muted()))).append("</w:p>");
            }
            default -> {
                body.append("<w:p><w:pPr><w:tabs><w:tab w:val=\"right\" w:pos=\"").append(contentTwips).append("\"/></w:tabs><w:spacing w:after=\"40\"/></w:pPr>")
                        .append(run(d.brand().toUpperCase(Locale.ROOT), true, 15, accent)).append("<w:r><w:tab/></w:r>")
                        .append(run(spec.date(), false, 18, hex(d.muted()))).append("</w:p>");
                body.append("<w:p><w:pPr><w:pBdr><w:bottom w:val=\"single\" w:sz=\"24\" w:space=\"8\" w:color=\"").append(accent)
                        .append("\"/></w:pBdr><w:spacing w:after=\"120\"/></w:pPr>").append(run(spec.title(), true, 48, hex(d.ink()))).append("</w:p>");
                if (!spec.subtitle().isEmpty()) {
                    body.append("<w:p>").append(run(spec.subtitle(), false, 23, hex(d.muted()))).append("</w:p>");
                }
                if (!spec.author().isEmpty()) {
                    body.append("<w:p>").append(run("Prepared by " + spec.author(), false, 18, hex(d.muted()))).append("</w:p>");
                }
            }
        }
    }

    private void block(Block b) {
        switch (b) {
            case DocSpec.Heading h -> body.append("<w:p><w:pPr><w:pStyle w:val=\"Heading").append(h.level()).append("\"/></w:pPr>")
                    .append(run(h.text(), true, 0, null)).append("</w:p>");
            case DocSpec.Para p -> body.append("<w:p>").append(rich(p.text(), 20, hex(d.ink()))).append("</w:p>");
            case DocSpec.Bullets l -> {
                int n = 1;
                for (String item : l.items()) {
                    body.append("<w:p><w:pPr><w:tabs><w:tab w:val=\"left\" w:pos=\"420\"/></w:tabs><w:spacing w:after=\"50\"/><w:ind w:left=\"420\" w:hanging=\"300\"/></w:pPr>")
                            .append(run(l.ordered() ? (n++) + "." : "•", true, 20, hex(d.accent()))).append("<w:r><w:tab/></w:r>")
                            .append(rich(item, 20, hex(d.ink()))).append("</w:p>");
                }
                body.append("<w:p><w:pPr><w:spacing w:after=\"40\"/></w:pPr></w:p>");
            }
            case DocSpec.Table t -> table(t);
            case DocSpec.Metrics m -> metrics(m);
            case DocSpec.Chart c -> chart(c);
            case DocSpec.Callout c -> callout(c);
            case DocSpec.Quote q -> {
                body.append("<w:p><w:pPr><w:pBdr><w:left w:val=\"single\" w:sz=\"24\" w:space=\"10\" w:color=\"").append(hex(d.accent()))
                        .append("\"/></w:pBdr><w:spacing w:before=\"120\" w:after=\"").append(q.by().isEmpty() ? 160 : 20).append("\"/><w:ind w:left=\"280\"/></w:pPr>")
                        .append(run(q.text(), false, 22, hex(d.ink()))).append("</w:p>");
                if (!q.by().isEmpty()) {
                    body.append("<w:p><w:pPr><w:pBdr><w:left w:val=\"single\" w:sz=\"24\" w:space=\"10\" w:color=\"").append(hex(d.accent()))
                            .append("\"/></w:pBdr><w:spacing w:after=\"160\"/><w:ind w:left=\"280\"/></w:pPr>")
                            .append(run("— " + q.by(), false, 18, hex(d.muted()))).append("</w:p>");
                }
            }
            case DocSpec.Pairs p -> pairs(p);
            case DocSpec.Divider x -> body.append("<w:p><w:pPr><w:pBdr><w:bottom w:val=\"single\" w:sz=\"6\" w:space=\"1\" w:color=\"")
                    .append(hex(d.rule())).append("\"/></w:pBdr><w:spacing w:before=\"120\" w:after=\"160\"/></w:pPr></w:p>");
            case DocSpec.PageBreak x -> body.append("<w:p><w:r><w:br w:type=\"page\"/></w:r></w:p>");
        }
    }

    private void table(DocSpec.Table t) {
        int cols = t.columns().size();
        int size = cols <= 6 ? 18 : cols <= 9 ? 16 : cols <= 13 ? 14 : 12;
        if (!t.title().isEmpty()) {
            body.append("<w:p><w:pPr><w:keepNext/><w:spacing w:before=\"160\" w:after=\"80\"/></w:pPr>")
                    .append(run(t.title(), true, 21, hex(d.ink()))).append("</w:p>");
        }
        int[] w = widths(t);
        String rule = hex(d.rule());
        String accent = hex(d.accent());
        body.append("<w:tbl><w:tblPr><w:tblW w:w=\"").append(contentTwips).append("\" w:type=\"dxa\"/><w:tblLayout w:type=\"fixed\"/><w:tblBorders>");
        switch (d.tableLook()) {
            case Design.GRID -> body.append("<w:top w:val=\"single\" w:sz=\"4\" w:color=\"").append(rule).append("\"/><w:left w:val=\"single\" w:sz=\"4\" w:color=\"").append(rule)
                    .append("\"/><w:bottom w:val=\"single\" w:sz=\"4\" w:color=\"").append(rule).append("\"/><w:right w:val=\"single\" w:sz=\"4\" w:color=\"").append(rule)
                    .append("\"/><w:insideH w:val=\"single\" w:sz=\"4\" w:color=\"").append(rule).append("\"/><w:insideV w:val=\"single\" w:sz=\"4\" w:color=\"").append(rule).append("\"/>");
            case Design.RULED -> body.append("<w:top w:val=\"single\" w:sz=\"8\" w:color=\"").append(accent).append("\"/><w:bottom w:val=\"single\" w:sz=\"8\" w:color=\"").append(accent)
                    .append("\"/><w:insideH w:val=\"single\" w:sz=\"4\" w:color=\"").append(rule).append("\"/>");
            default -> body.append("<w:bottom w:val=\"single\" w:sz=\"4\" w:color=\"").append(rule).append("\"/><w:insideH w:val=\"single\" w:sz=\"4\" w:color=\"").append(rule).append("\"/>");
        }
        body.append("</w:tblBorders><w:tblCellMar><w:top w:w=\"50\" w:type=\"dxa\"/><w:left w:w=\"100\" w:type=\"dxa\"/><w:bottom w:w=\"50\" w:type=\"dxa\"/><w:right w:w=\"100\" w:type=\"dxa\"/></w:tblCellMar></w:tblPr><w:tblGrid>");
        for (int x : w) {
            body.append("<w:gridCol w:w=\"").append(x).append("\"/>");
        }
        body.append("</w:tblGrid>");
        boolean ruled = Design.RULED.equals(d.tableLook());
        // header
        body.append("<w:tr><w:trPr><w:cantSplit/><w:tblHeader/></w:trPr>");
        for (int c = 0; c < cols; c++) {
            String fill = ruled ? null : accent;
            String color = ruled ? hex(d.ink()) : hex(d.onAccent());
            cell(w[c], fill, t.align().get(c), run(t.columns().get(c), true, size, color), null);
        }
        body.append("</w:tr>");
        int i = 0;
        for (List<String> row : t.rows()) {
            body.append("<w:tr><w:trPr><w:cantSplit/></w:trPr>");
            String fill = d.zebra() && i % 2 == 1 ? hex(d.tint()) : null;
            for (int c = 0; c < cols; c++) {
                cell(w[c], fill, t.align().get(c), run(row.get(c), false, size, hex(d.ink())), null);
            }
            body.append("</w:tr>");
            i++;
        }
        if (!t.totals().isEmpty()) {
            body.append("<w:tr><w:trPr><w:cantSplit/></w:trPr>");
            for (int c = 0; c < cols; c++) {
                cell(w[c], hex(d.tint()), t.align().get(c), run(t.totals().get(c), true, size, hex(d.ink())),
                        "<w:top w:val=\"single\" w:sz=\"8\" w:color=\"" + accent + "\"/>");
            }
            body.append("</w:tr>");
        }
        body.append("</w:tbl><w:p><w:pPr><w:spacing w:after=\"120\"/></w:pPr></w:p>");
    }

    private void cell(int width, String fill, String align, String content, String borders) {
        body.append("<w:tc><w:tcPr><w:tcW w:w=\"").append(width).append("\" w:type=\"dxa\"/>");
        if (borders != null) {
            body.append("<w:tcBorders>").append(borders).append("</w:tcBorders>");
        }
        if (fill != null) {
            body.append("<w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"").append(fill).append("\"/>");
        }
        body.append("<w:vAlign w:val=\"center\"/></w:tcPr><w:p><w:pPr><w:spacing w:after=\"0\" w:line=\"250\" w:lineRule=\"auto\"/><w:jc w:val=\"")
                .append(align.equals("right") ? "right" : align.equals("center") ? "center" : "left").append("\"/></w:pPr>")
                .append(content).append("</w:p></w:tc>");
    }

    private int[] widths(DocSpec.Table t) {
        int cols = t.columns().size();
        int size = cols <= 6 ? 18 : cols <= 9 ? 16 : cols <= 13 ? 14 : 12;
        double pts = size / 2.0;
        int base = d.fontBase();
        double[] min = new double[cols];
        double[] want = new double[cols];
        for (int c = 0; c < cols; c++) {
            double word = longestWord(t.columns().get(c), base + 1, pts);
            double full = TextMetrics.STANDARD.width(t.columns().get(c), base + 1, pts);
            int n = 0;
            for (List<String> row : t.rows()) {
                if (n++ > 200) {
                    break;
                }
                String v = row.get(c);
                word = Math.max(word, longestWord(v, base, pts));
                full = Math.max(full, TextMetrics.STANDARD.width(v, base, pts));
            }
            if (!t.totals().isEmpty()) {
                word = Math.max(word, longestWord(t.totals().get(c), base + 1, pts));
                full = Math.max(full, TextMetrics.STANDARD.width(t.totals().get(c), base + 1, pts));
            }
            min[c] = Math.min(word, 150) * 20 * 1.1 + 240;
            want[c] = Math.min(full, 230) * 20 * 1.1 + 240;
            want[c] = Math.max(want[c], min[c]);
        }
        double minSum = 0;
        double wantSum = 0;
        for (int c = 0; c < cols; c++) {
            minSum += min[c];
            wantSum += want[c];
        }
        int[] w = new int[cols];
        if (wantSum <= contentTwips) {
            double extra = (contentTwips - wantSum) / cols;
            for (int c = 0; c < cols; c++) {
                w[c] = (int) Math.round(want[c] + extra);
            }
        } else if (minSum >= contentTwips) {
            for (int c = 0; c < cols; c++) {
                w[c] = (int) Math.round(min[c] * contentTwips / minSum);
            }
        } else {
            double room = contentTwips - minSum;
            double spare = wantSum - minSum;
            for (int c = 0; c < cols; c++) {
                w[c] = (int) Math.round(min[c] + room * (want[c] - min[c]) / spare);
            }
        }
        int used = 0;
        for (int x : w) {
            used += x;
        }
        w[cols - 1] += contentTwips - used;
        return w;
    }

    private static double longestWord(String s, int font, double pts) {
        double best = 0;
        for (String word : s.split("\\s+")) {
            best = Math.max(best, TextMetrics.STANDARD.width(word, font, pts));
        }
        return best;
    }

    private void metrics(DocSpec.Metrics m) {
        int per = Math.min(m.items().size(), d.landscape() ? 5 : 4);
        int w = contentTwips / per;
        List<DocSpec.Metric> items = m.items();
        for (int i = 0; i < items.size(); i += per) {
            body.append("<w:tbl><w:tblPr><w:tblW w:w=\"").append(contentTwips).append("\" w:type=\"dxa\"/><w:tblLayout w:type=\"fixed\"/><w:tblCellSpacing w:w=\"60\" w:type=\"dxa\"/>"
                    + "<w:tblCellMar><w:top w:w=\"100\" w:type=\"dxa\"/><w:left w:w=\"160\" w:type=\"dxa\"/><w:bottom w:w=\"100\" w:type=\"dxa\"/><w:right w:w=\"120\" w:type=\"dxa\"/></w:tblCellMar></w:tblPr><w:tblGrid>");
            for (int j = 0; j < per; j++) {
                body.append("<w:gridCol w:w=\"").append(w).append("\"/>");
            }
            body.append("</w:tblGrid><w:tr><w:trPr><w:cantSplit/></w:trPr>");
            for (int j = 0; j < per; j++) {
                if (i + j < items.size()) {
                    DocSpec.Metric it = items.get(i + j);
                    body.append("<w:tc><w:tcPr><w:tcW w:w=\"").append(w).append("\" w:type=\"dxa\"/><w:tcBorders><w:left w:val=\"single\" w:sz=\"24\" w:color=\"")
                            .append(hex(d.accent())).append("\"/></w:tcBorders><w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"").append(hex(d.tint())).append("\"/></w:tcPr>")
                            .append("<w:p><w:pPr><w:spacing w:after=\"20\"/></w:pPr>").append(run(it.label().toUpperCase(Locale.ROOT), true, 14, hex(d.muted()))).append("</w:p>")
                            .append("<w:p><w:pPr><w:spacing w:after=\"20\"/></w:pPr>").append(run(it.value(), true, 34, hex(d.accent()))).append("</w:p>")
                            .append("<w:p><w:pPr><w:spacing w:after=\"0\"/></w:pPr>").append(run(it.note(), false, 15, hex(d.muted()))).append("</w:p></w:tc>");
                } else {
                    body.append("<w:tc><w:tcPr><w:tcW w:w=\"").append(w).append("\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:spacing w:after=\"0\"/></w:pPr></w:p></w:tc>");
                }
            }
            body.append("</w:tr></w:tbl><w:p><w:pPr><w:spacing w:after=\"60\"/></w:pPr></w:p>");
        }
    }

    private void callout(DocSpec.Callout c) {
        int tone = switch (c.tone()) {
            case "success" -> 0x15803D;
            case "warning" -> 0xB45309;
            case "danger" -> 0xB91C1C;
            default -> 0x2563EB;
        };
        String color = hex(tone);
        body.append("<w:tbl><w:tblPr><w:tblW w:w=\"").append(contentTwips).append("\" w:type=\"dxa\"/><w:tblLayout w:type=\"fixed\"/>"
                + "<w:tblCellMar><w:top w:w=\"140\" w:type=\"dxa\"/><w:left w:w=\"220\" w:type=\"dxa\"/><w:bottom w:w=\"140\" w:type=\"dxa\"/><w:right w:w=\"200\" w:type=\"dxa\"/></w:tblCellMar></w:tblPr>"
                + "<w:tblGrid><w:gridCol w:w=\"").append(contentTwips).append("\"/></w:tblGrid><w:tr><w:trPr><w:cantSplit/></w:trPr><w:tc><w:tcPr><w:tcW w:w=\"")
                .append(contentTwips).append("\" w:type=\"dxa\"/><w:tcBorders><w:left w:val=\"single\" w:sz=\"36\" w:color=\"").append(color)
                .append("\"/></w:tcBorders><w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"").append(hex(Design.mix(tone, 0xFFFFFF, 0.91))).append("\"/></w:tcPr>");
        if (!c.title().isEmpty()) {
            body.append("<w:p><w:pPr><w:spacing w:after=\"40\"/></w:pPr>").append(run(c.title(), true, 21, color)).append("</w:p>");
        }
        body.append("<w:p><w:pPr><w:spacing w:after=\"0\"/></w:pPr>").append(rich(c.text(), 20, hex(d.ink()))).append("</w:p></w:tc></w:tr></w:tbl>"
                + "<w:p><w:pPr><w:spacing w:after=\"100\"/></w:pPr></w:p>");
    }

    private void pairs(DocSpec.Pairs p) {
        if (!p.title().isEmpty()) {
            body.append("<w:p><w:pPr><w:keepNext/><w:spacing w:before=\"160\" w:after=\"60\"/></w:pPr>").append(run(p.title(), true, 21, hex(d.ink()))).append("</w:p>");
        }
        int a = (int) (contentTwips * 0.32);
        int b = contentTwips - a;
        body.append("<w:tbl><w:tblPr><w:tblW w:w=\"").append(contentTwips).append("\" w:type=\"dxa\"/><w:tblLayout w:type=\"fixed\"/><w:tblBorders><w:insideH w:val=\"single\" w:sz=\"4\" w:color=\"")
                .append(hex(d.rule())).append("\"/><w:bottom w:val=\"single\" w:sz=\"4\" w:color=\"").append(hex(d.rule()))
                .append("\"/></w:tblBorders><w:tblCellMar><w:top w:w=\"60\" w:type=\"dxa\"/><w:left w:w=\"60\" w:type=\"dxa\"/><w:bottom w:w=\"60\" w:type=\"dxa\"/><w:right w:w=\"60\" w:type=\"dxa\"/></w:tblCellMar></w:tblPr><w:tblGrid><w:gridCol w:w=\"")
                .append(a).append("\"/><w:gridCol w:w=\"").append(b).append("\"/></w:tblGrid>");
        for (DocSpec.Pair pair : p.items()) {
            body.append("<w:tr><w:trPr><w:cantSplit/></w:trPr>");
            cell(a, null, "left", run(pair.label(), false, 19, hex(d.muted())), null);
            cell(b, null, "left", run(pair.value(), true, 20, hex(d.ink())), null);
            body.append("</w:tr>");
        }
        body.append("</w:tbl><w:p><w:pPr><w:spacing w:after=\"100\"/></w:pPr></w:p>");
    }

    private void chart(DocSpec.Chart c) {
        if (!c.title().isEmpty()) {
            body.append("<w:p><w:pPr><w:keepNext/><w:spacing w:before=\"160\" w:after=\"60\"/></w:pPr>").append(run(c.title(), true, 21, hex(d.ink()))).append("</w:p>");
        }
        byte[] png = AwtSupport.available() ? chartPng(c) : null;
        if (png == null) {
            List<String> cols = new ArrayList<>();
            cols.add("");
            for (DocSpec.Series s : c.series()) {
                cols.add(s.name());
            }
            List<List<String>> rows = new ArrayList<>();
            for (int i = 0; i < c.labels().size(); i++) {
                List<String> row = new ArrayList<>();
                row.add(c.labels().get(i));
                for (DocSpec.Series s : c.series()) {
                    row.add(i < s.values().size() ? SpecParser.number(s.values().get(i), -1) : "");
                }
                rows.add(row);
            }
            List<String> align = new ArrayList<>();
            for (int i = 0; i < cols.size(); i++) {
                align.add(i == 0 ? "left" : "right");
            }
            table(new DocSpec.Table("", cols, rows, List.of(), align));
            return;
        }
        images.add(png);
        double wPt = (contentTwips / 20.0);
        double hPt = c.kind().equals("pie") || c.kind().equals("donut") ? 210 : 220;
        long cx = Math.round(wPt * 12700);
        long cy = Math.round(hPt * 12700);
        int id = drawingId++;
        body.append("<w:p><w:pPr><w:keepLines/><w:spacing w:after=\"160\"/></w:pPr><w:r><w:drawing><wp:inline distT=\"0\" distB=\"0\" distL=\"0\" distR=\"0\">"
                + "<wp:extent cx=\"").append(cx).append("\" cy=\"").append(cy).append("\"/><wp:docPr id=\"").append(id).append("\" name=\"Chart ").append(id)
                .append("\" descr=\"").append(Xml.esc(c.title().isEmpty() ? "Chart" : c.title())).append("\"/>"
                        + "<a:graphic><a:graphicData uri=\"http://schemas.openxmlformats.org/drawingml/2006/picture\"><pic:pic><pic:nvPicPr><pic:cNvPr id=\"")
                .append(id).append("\" name=\"chart").append(id).append(".png\"/><pic:cNvPicPr/></pic:nvPicPr><pic:blipFill><a:blip r:embed=\"rIdImg")
                .append(images.size()).append("\"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill><pic:spPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"")
                .append(cx).append("\" cy=\"").append(cy).append("\"/></a:xfrm><a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></pic:spPr></pic:pic>"
                        + "</a:graphicData></a:graphic></wp:inline></w:drawing></w:r></w:p>");
    }

    private byte[] chartPng(DocSpec.Chart c) {
        try {
            AwtSupport.Metrics metrics = new AwtSupport.Metrics();
            double wPt = contentTwips / 20.0;
            double hPt = c.kind().equals("pie") || c.kind().equals("donut") ? 210 : 220;
            List<Cmd> cmds = Layouter.chartOnly(c, wPt, hPt, light, metrics);
            double scale = 2.4;
            BufferedImage img = new BufferedImage((int) Math.round(wPt * scale), (int) Math.round(hPt * scale), BufferedImage.TYPE_INT_RGB);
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

    // text

    private String rich(String text, int halfPts, String color) {
        StringBuilder sb = new StringBuilder();
        String[] parts = text.split("\\*\\*", -1);
        for (int i = 0; i < parts.length; i++) {
            if (!parts[i].isEmpty()) {
                sb.append(run(parts[i], i % 2 == 1, halfPts, color));
            }
        }
        return sb.toString();
    }

    private String run(String text, boolean bold, int halfPts, String color) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder("<w:r><w:rPr>");
        if (bold) {
            sb.append("<w:b/><w:bCs/>");
        }
        if (color != null) {
            sb.append("<w:color w:val=\"").append(color).append("\"/>");
        }
        if (halfPts > 0) {
            sb.append("<w:sz w:val=\"").append(halfPts).append("\"/><w:szCs w:val=\"").append(halfPts).append("\"/>");
        }
        sb.append("</w:rPr>");
        String[] lines = text.replace("**", "").split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) {
                sb.append("<w:br/>");
            }
            sb.append("<w:t xml:space=\"preserve\">").append(Xml.esc(lines[i])).append("</w:t>");
        }
        return sb.append("</w:r>").toString();
    }

    private static String hex(int rgb) {
        return String.format(Locale.ROOT, "%06X", rgb & 0xFFFFFF);
    }

    private static String clip(String s, int max) {
        return s.length() > max ? s.substring(0, max - 1) + "…" : s;
    }
}
