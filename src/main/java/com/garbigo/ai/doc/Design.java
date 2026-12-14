package com.garbigo.ai.doc;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * How a document looks: colours, how the top of the page is laid out, how tables are drawn and which kind of letters are
 * used. The same values drive every format, so a PDF, a Word file, a web page and a picture of the same document look
 * like one family. Colours are 0xRRGGBB.
 */
public record Design(
        String theme,
        String name,
        int accent,
        String layout,
        String tableLook,
        String font,
        boolean zebra,
        boolean dark,
        String orientation,
        boolean cover,
        boolean pageNumbers,
        String footer,
        String brand,
        int ink,
        int muted,
        int rule,
        int paper) {

    public static final String BAND = "band";
    public static final String PLAIN = "plain";
    public static final String CENTERED = "centered";
    public static final String FILLED = "filled";
    public static final String RULED = "ruled";
    public static final String GRID = "grid";

    public boolean landscape() {
        return "landscape".equals(orientation);
    }

    /** A very light version of the accent, for stripes and boxes. */
    public int tint() {
        return mix(accent, paper, 0.90);
    }

    /** A light version of the accent, for lines. */
    public int soft() {
        return mix(accent, paper, 0.70);
    }

    /** White or near black, whichever reads on the accent colour. */
    public int onAccent() {
        return luminance(accent) > 0.55 ? 0x16181D : 0xFFFFFF;
    }

    /** The standard face drawn in PDF and pictures: 0 sans, 2 serif, 4 mono. Add one for bold. Word, Excel, web pages and emails show the real typeface. */
    public int fontBase() {
        return Typefaces.base(font);
    }

    public Design with(Map<String, Object> over) {
        if (over == null || over.isEmpty()) {
            return this;
        }
        int newAccent = accent;
        Object a = over.get("accent");
        if (a instanceof String s && parseColor(s) >= 0) {
            newAccent = parseColor(s);
        }
        String newLayout = pick(over.get("layout"), layout, BAND, PLAIN, CENTERED);
        String newLook = pick(over.get("tableLook"), tableLook, FILLED, RULED, GRID);
        String newFont = over.get("font") instanceof String f && Typefaces.known(f) ? Typefaces.of(f).id() : font;
        String newOrientation = pick(over.get("orientation"), orientation, "portrait", "landscape");
        boolean newZebra = over.get("zebra") instanceof Boolean b ? b : zebra;
        boolean newCover = over.get("cover") instanceof Boolean b ? b : cover;
        boolean newNumbers = over.get("pageNumbers") instanceof Boolean b ? b : pageNumbers;
        String newFooter = over.get("footer") instanceof String s ? clip(s, 140) : footer;
        String newBrand = over.get("brand") instanceof String s && !s.isBlank() ? clip(s, 60) : brand;
        return new Design(theme, name, newAccent, newLayout, newLook, newFont, newZebra, dark, newOrientation, newCover,
                newNumbers, newFooter, newBrand, ink, muted, rule, paper);
    }

    /** The same look on a white page, for formats that cannot show a dark page. */
    public Design light() {
        if (!dark) {
            return this;
        }
        int a = Design.luminance(accent) > 0.45 ? mix(accent, 0x000000, 0.35) : accent;
        return new Design(theme, name, a, layout, tableLook, font, zebra, false, orientation, cover, pageNumbers, footer,
                brand, 0x1F2430, 0x6B7280, 0xD9DCE3, 0xFFFFFF);
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("theme", theme);
        m.put("accent", hex(accent));
        m.put("layout", layout);
        m.put("tableLook", tableLook);
        m.put("font", font);
        m.put("zebra", zebra);
        m.put("orientation", orientation);
        m.put("cover", cover);
        m.put("pageNumbers", pageNumbers);
        m.put("footer", footer);
        m.put("brand", brand);
        return m;
    }

    // colour helpers

    public static String hex(int rgb) {
        return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
    }

    /** Accepts #RRGGBB, RRGGBB and #RGB. Returns -1 when it is not a colour. */
    public static int parseColor(String text) {
        if (text == null) {
            return -1;
        }
        String s = text.strip();
        if (s.startsWith("#")) {
            s = s.substring(1);
        }
        try {
            if (s.length() == 3) {
                s = "" + s.charAt(0) + s.charAt(0) + s.charAt(1) + s.charAt(1) + s.charAt(2) + s.charAt(2);
            }
            if (s.length() != 6) {
                return -1;
            }
            return Integer.parseInt(s, 16);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static int mix(int a, int b, double toB) {
        int r = (int) Math.round(((a >> 16) & 255) * (1 - toB) + ((b >> 16) & 255) * toB);
        int g = (int) Math.round(((a >> 8) & 255) * (1 - toB) + ((b >> 8) & 255) * toB);
        int bl = (int) Math.round((a & 255) * (1 - toB) + (b & 255) * toB);
        return (r << 16) | (g << 8) | bl;
    }

    public static double luminance(int rgb) {
        double r = lin(((rgb >> 16) & 255) / 255.0);
        double g = lin(((rgb >> 8) & 255) / 255.0);
        double b = lin((rgb & 255) / 255.0);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double lin(double c) {
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static String pick(Object value, String current, String... allowed) {
        if (value instanceof String s) {
            String v = s.strip().toLowerCase(Locale.ROOT);
            for (String a : allowed) {
                if (a.equals(v)) {
                    return a;
                }
            }
        }
        return current;
    }

    private static String clip(String s, int max) {
        String t = s.strip().replaceAll("[\\r\\n\\t]+", " ");
        return t.length() > max ? t.substring(0, max) : t;
    }
}
