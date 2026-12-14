package com.garbigo.ai.doc;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

/**
 * Writes a PDF by hand: pages of drawing commands, the six standard fonts (no font files needed) and compressed page
 * streams. Text uses Windows ANSI, so Latin letters, accents, quotes, dashes and the euro sign print as they should.
 */
final class PdfRenderer {

    private PdfRenderer() {
    }

    static byte[] render(Layouter.Result layout, DocSpec spec, Design design) {
        List<byte[]> objects = new ArrayList<>();
        int pageCount = layout.pages().size();
        // Objects: 1 catalog, 2 pages, 3..8 fonts, 9 info, then for each page a page object and its content stream.
        int firstPage = 10;
        List<Integer> kids = new ArrayList<>();
        for (int i = 0; i < pageCount; i++) {
            kids.add(firstPage + i * 2);
        }

        objects.add(bytes("<< /Type /Catalog /Pages 2 0 R /Lang (en) /ViewerPreferences << /DisplayDocTitle true >> >>"));
        StringBuilder kidRefs = new StringBuilder();
        for (int k : kids) {
            kidRefs.append(k).append(" 0 R ");
        }
        objects.add(bytes("<< /Type /Pages /Count " + pageCount + " /Kids [" + kidRefs.toString().trim() + "] >>"));
        for (int f = 0; f < 6; f++) {
            objects.add(bytes("<< /Type /Font /Subtype /Type1 /BaseFont /" + PdfFonts.BASE_NAMES[f]
                    + " /Encoding /WinAnsiEncoding >>"));
        }
        objects.add(bytes("<< /Title (" + escape(spec.title()) + ") /Author (" + escape(spec.author().isEmpty() ? design.brand() : spec.author())
                + ") /Creator (Garbigo AI) /Producer (Garbigo AI) /CreationDate (D:"
                + ZonedDateTime.now(ZoneOffset.UTC).format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss", Locale.ROOT)) + "Z) >>"));

        String fontRes = "/Font << /F0 3 0 R /F1 4 0 R /F2 5 0 R /F3 6 0 R /F4 7 0 R /F5 8 0 R >>";
        for (int i = 0; i < pageCount; i++) {
            int contentObj = firstPage + i * 2 + 1;
            objects.add(bytes("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 " + num(layout.width()) + " " + num(layout.height())
                    + "] /Resources << " + fontRes + " >> /Contents " + contentObj + " 0 R >>"));
            byte[] content = deflate(content(layout.pages().get(i), layout.height()));
            ByteArrayOutputStream stream = new ByteArrayOutputStream();
            write(stream, "<< /Length " + content.length + " /Filter /FlateDecode >>\nstream\n");
            stream.writeBytes(content);
            write(stream, "\nendstream");
            objects.add(stream.toByteArray());
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        write(out, "%PDF-1.4\n%âãÏÓ\n");
        List<Integer> offsets = new ArrayList<>();
        for (int i = 0; i < objects.size(); i++) {
            offsets.add(out.size());
            write(out, (i + 1) + " 0 obj\n");
            out.writeBytes(objects.get(i));
            write(out, "\nendobj\n");
        }
        int xref = out.size();
        write(out, "xref\n0 " + (objects.size() + 1) + "\n0000000000 65535 f \n");
        for (int off : offsets) {
            write(out, String.format(Locale.ROOT, "%010d 00000 n \n", off));
        }
        write(out, "trailer\n<< /Size " + (objects.size() + 1) + " /Root 1 0 R /Info 9 0 R >>\nstartxref\n" + xref + "\n%%EOF\n");
        return out.toByteArray();
    }

    private static byte[] content(List<Cmd> cmds, double pageH) {
        StringBuilder sb = new StringBuilder(8192);
        for (Cmd c : cmds) {
            switch (c) {
                case Cmd.Box b -> box(sb, b, pageH);
                case Cmd.Ln l -> {
                    sb.append(color(l.color(), true)).append(num(l.width())).append(" w ")
                            .append(num(l.x1())).append(' ').append(num(pageH - l.y1())).append(" m ")
                            .append(num(l.x2())).append(' ').append(num(pageH - l.y2())).append(" l S\n");
                }
                case Cmd.Poly p -> poly(sb, p, pageH);
                case Cmd.Txt t -> {
                    if (t.s().isEmpty()) {
                        break;
                    }
                    sb.append("BT ").append(color(t.color(), false)).append("/F").append(t.font()).append(' ')
                            .append(num(t.size())).append(" Tf ").append(num(t.x())).append(' ').append(num(pageH - t.y()))
                            .append(" Td (").append(escape(t.s())).append(") Tj ET\n");
                }
            }
        }
        return sb.toString().getBytes(StandardCharsets.ISO_8859_1);
    }

    private static void box(StringBuilder sb, Cmd.Box b, double pageH) {
        boolean fill = b.fill() >= 0;
        boolean stroke = b.stroke() >= 0 && b.strokeWidth() > 0;
        if (!fill && !stroke) {
            return;
        }
        if (fill) {
            sb.append(color(b.fill(), false));
        }
        if (stroke) {
            sb.append(color(b.stroke(), true)).append(num(b.strokeWidth())).append(" w ");
        }
        double x = b.x();
        double y = pageH - b.y() - b.h();
        double w = b.w();
        double h = b.h();
        double r = Math.min(b.radius(), Math.min(w, h) / 2);
        if (r <= 0.01) {
            sb.append(num(x)).append(' ').append(num(y)).append(' ').append(num(w)).append(' ').append(num(h)).append(" re ");
        } else {
            double k = r * 0.5523;
            sb.append(num(x + r)).append(' ').append(num(y)).append(" m ")
                    .append(num(x + w - r)).append(' ').append(num(y)).append(" l ")
                    .append(num(x + w - r + k)).append(' ').append(num(y)).append(' ').append(num(x + w)).append(' ')
                    .append(num(y + r - k)).append(' ').append(num(x + w)).append(' ').append(num(y + r)).append(" c ")
                    .append(num(x + w)).append(' ').append(num(y + h - r)).append(" l ")
                    .append(num(x + w)).append(' ').append(num(y + h - r + k)).append(' ').append(num(x + w - r + k)).append(' ')
                    .append(num(y + h)).append(' ').append(num(x + w - r)).append(' ').append(num(y + h)).append(" c ")
                    .append(num(x + r)).append(' ').append(num(y + h)).append(" l ")
                    .append(num(x + r - k)).append(' ').append(num(y + h)).append(' ').append(num(x)).append(' ')
                    .append(num(y + h - r + k)).append(' ').append(num(x)).append(' ').append(num(y + h - r)).append(" c ")
                    .append(num(x)).append(' ').append(num(y + r)).append(" l ")
                    .append(num(x)).append(' ').append(num(y + r - k)).append(' ').append(num(x + r - k)).append(' ')
                    .append(num(y)).append(' ').append(num(x + r)).append(' ').append(num(y)).append(" c h ");
        }
        sb.append(fill && stroke ? "B" : fill ? "f" : "S").append('\n');
    }

    private static void poly(StringBuilder sb, Cmd.Poly p, double pageH) {
        double[] a = p.pts();
        if (a.length < 4) {
            return;
        }
        boolean fill = p.fill() >= 0;
        boolean stroke = p.stroke() >= 0 && p.strokeWidth() > 0;
        if (!fill && !stroke) {
            return;
        }
        if (fill) {
            sb.append(color(p.fill(), false));
        }
        if (stroke) {
            sb.append(color(p.stroke(), true)).append(num(p.strokeWidth())).append(" w 1 j 1 J ");
        }
        sb.append(num(a[0])).append(' ').append(num(pageH - a[1])).append(" m ");
        for (int i = 2; i + 1 < a.length; i += 2) {
            sb.append(num(a[i])).append(' ').append(num(pageH - a[i + 1])).append(" l ");
        }
        if (fill) {
            sb.append("h ");
        }
        sb.append(fill && stroke ? "B" : fill ? "f" : "S").append('\n');
    }

    private static String color(int rgb, boolean stroke) {
        return num(((rgb >> 16) & 255) / 255.0) + " " + num(((rgb >> 8) & 255) / 255.0) + " " + num((rgb & 255) / 255.0)
                + (stroke ? " RG " : " rg ");
    }

    /** A number with at most three decimals and no exponent. */
    static String num(double v) {
        if (v == Math.rint(v)) {
            return Long.toString((long) v);
        }
        String s = String.format(Locale.ROOT, "%.3f", v);
        int end = s.length();
        while (s.charAt(end - 1) == '0') {
            end--;
        }
        if (s.charAt(end - 1) == '.') {
            end--;
        }
        return s.substring(0, end);
    }

    /** Text as a PDF string body: Windows ANSI, with brackets, backslashes and high characters escaped. */
    static String escape(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            int code = PdfFonts.code(s.charAt(i));
            if (code == '(' || code == ')' || code == '\\') {
                sb.append('\\').append((char) code);
            } else if (code < 32 || code > 126) {
                sb.append('\\').append(String.format(Locale.ROOT, "%03o", code));
            } else {
                sb.append((char) code);
            }
        }
        return sb.toString();
    }

    private static byte[] deflate(byte[] data) {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (DeflaterOutputStream dos = new DeflaterOutputStream(bos, new Deflater(Deflater.BEST_COMPRESSION))) {
            dos.write(data);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        return bos.toByteArray();
    }

    private static byte[] bytes(String s) {
        return s.getBytes(StandardCharsets.ISO_8859_1);
    }

    private static void write(ByteArrayOutputStream out, String s) {
        out.writeBytes(s.getBytes(StandardCharsets.ISO_8859_1));
    }
}
