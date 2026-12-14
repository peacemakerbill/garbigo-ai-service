package com.garbigo.ai.doc;

import java.util.List;
import java.util.Locale;

/** Draws laid out pages as an SVG picture. One tall picture, no page breaks. */
final class SvgRenderer {

    private SvgRenderer() {
    }

    static String document(Layouter.Result layout) {
        StringBuilder sb = new StringBuilder(16384);
        String w = PdfRenderer.num(layout.width());
        String h = PdfRenderer.num(layout.height());
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(w).append("\" height=\"").append(h)
                .append("\" viewBox=\"0 0 ").append(w).append(' ').append(h).append("\">\n");
        sb.append("<rect width=\"").append(w).append("\" height=\"").append(h).append("\" fill=\"#FFFFFF\"/>\n");
        for (List<Cmd> page : layout.pages()) {
            body(sb, page);
        }
        sb.append("</svg>\n");
        return sb.toString();
    }

    /** An inline fragment sized to its content, for embedding in a page. */
    static String fragment(List<Cmd> cmds, double width, double height) {
        StringBuilder sb = new StringBuilder(4096);
        String w = PdfRenderer.num(width);
        String h = PdfRenderer.num(height);
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 ").append(w).append(' ').append(h)
                .append("\" width=\"100%\" role=\"img\" style=\"max-width:").append(w).append("px;height:auto\">\n");
        body(sb, cmds);
        sb.append("</svg>");
        return sb.toString();
    }

    private static void body(StringBuilder sb, List<Cmd> cmds) {
        for (Cmd c : cmds) {
            switch (c) {
                case Cmd.Box b -> {
                    sb.append("<rect x=\"").append(n(b.x())).append("\" y=\"").append(n(b.y())).append("\" width=\"")
                            .append(n(b.w())).append("\" height=\"").append(n(b.h())).append('"');
                    if (b.radius() > 0.01) {
                        sb.append(" rx=\"").append(n(Math.min(b.radius(), Math.min(b.w(), b.h()) / 2))).append('"');
                    }
                    sb.append(paint(b.fill(), b.stroke(), b.strokeWidth())).append("/>\n");
                }
                case Cmd.Ln l -> sb.append("<line x1=\"").append(n(l.x1())).append("\" y1=\"").append(n(l.y1()))
                        .append("\" x2=\"").append(n(l.x2())).append("\" y2=\"").append(n(l.y2())).append("\" stroke=\"")
                        .append(Design.hex(l.color())).append("\" stroke-width=\"").append(n(l.width())).append("\"/>\n");
                case Cmd.Poly p -> {
                    double[] a = p.pts();
                    StringBuilder pts = new StringBuilder();
                    for (int i = 0; i + 1 < a.length; i += 2) {
                        pts.append(n(a[i])).append(',').append(n(a[i + 1])).append(' ');
                    }
                    boolean fill = p.fill() >= 0;
                    sb.append(fill ? "<polygon" : "<polyline").append(" points=\"").append(pts.toString().trim()).append('"')
                            .append(fill ? paint(p.fill(), p.stroke(), p.strokeWidth())
                                    : " fill=\"none\" stroke=\"" + Design.hex(p.stroke()) + "\" stroke-width=\"" + n(p.strokeWidth())
                                    + "\" stroke-linejoin=\"round\" stroke-linecap=\"round\"")
                            .append("/>\n");
                }
                case Cmd.Txt t -> {
                    if (t.s().isEmpty()) {
                        break;
                    }
                    String family = switch (t.font() / 2) {
                        case 1 -> "Georgia, 'Times New Roman', serif";
                        case 2 -> "'Courier New', Courier, monospace";
                        default -> "Helvetica, Arial, sans-serif";
                    };
                    sb.append("<text x=\"").append(n(t.x())).append("\" y=\"").append(n(t.y())).append("\" font-family=\"")
                            .append(family).append("\" font-size=\"").append(n(t.size())).append('"')
                            .append(t.font() % 2 == 1 ? " font-weight=\"700\"" : "")
                            .append(" fill=\"").append(Design.hex(t.color())).append("\" xml:space=\"preserve\">")
                            .append(escape(t.s())).append("</text>\n");
                }
            }
        }
    }

    private static String paint(int fill, int stroke, double sw) {
        StringBuilder sb = new StringBuilder();
        sb.append(" fill=\"").append(fill >= 0 ? Design.hex(fill) : "none").append('"');
        if (stroke >= 0 && sw > 0) {
            sb.append(" stroke=\"").append(Design.hex(stroke)).append("\" stroke-width=\"").append(n(sw)).append('"');
        }
        return sb.toString();
    }

    private static String n(double v) {
        return PdfRenderer.num(v);
    }

    static String escape(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                default -> {
                    if (c >= 32 || c == '\n') {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }

    static String lower(String s) {
        return s.toLowerCase(Locale.ROOT);
    }
}
