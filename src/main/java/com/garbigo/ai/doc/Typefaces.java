package com.garbigo.ai.doc;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The typefaces a document, spreadsheet or email can use. Each one is a family every Windows, Mac and Office install
 * already has, so a file opens with the font the person chose and nothing has to be embedded.
 *
 * <p>Word, Excel, web pages and emails use the chosen family. PDF, PNG, JPG and SVG are drawn by the service with the
 * three standard faces, so there each typeface draws as its nearest standard face: {@link Face#base()} is sans, serif or
 * mono. That keeps line breaks and page counts exact, and it is why the preview of a document shows the nearest face.
 */
public final class Typefaces {

    private Typefaces() {
    }

    /**
     * One choice.
     *
     * @param id    the value stored in settings and sent by the app
     * @param label the name people see
     * @param word  the family written into Word files
     * @param sheet the family written into Excel files
     * @param css   the font stack for web pages and emails
     * @param base  sans, serif or mono: the standard face used where the real one cannot be drawn
     * @param note  one line on how it looks
     */
    public record Face(String id, String label, String word, String sheet, String css, String base, String note) {
    }

    public static final List<Face> ALL = List.of(
            new Face("sans", "Sans", "Arial", "Calibri", "-apple-system, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif", "sans",
                    "Clean and modern. The default."),
            new Face("calibri", "Calibri", "Calibri", "Calibri", "Calibri, Carlito, 'Segoe UI', Roboto, Arial, sans-serif", "sans",
                    "Soft and compact, the Office look."),
            new Face("segoe", "Segoe UI", "Segoe UI", "Segoe UI", "'Segoe UI', Roboto, 'Helvetica Neue', Arial, sans-serif", "sans",
                    "Friendly and very readable on screen."),
            new Face("verdana", "Verdana", "Verdana", "Verdana", "Verdana, Geneva, 'DejaVu Sans', sans-serif", "sans",
                    "Wide and open, easy to read at small sizes."),
            new Face("trebuchet", "Trebuchet", "Trebuchet MS", "Trebuchet MS", "'Trebuchet MS', 'Lucida Grande', 'Segoe UI', sans-serif", "sans",
                    "Humanist with a little character."),
            new Face("century", "Century Gothic", "Century Gothic", "Century Gothic",
                    "'Century Gothic', 'Avenir Next', Avenir, Futura, 'Trebuchet MS', sans-serif", "sans",
                    "Round and geometric, good for titles and posters."),
            new Face("serif", "Serif", "Times New Roman", "Times New Roman", "Georgia, 'Times New Roman', serif", "serif",
                    "Formal and traditional."),
            new Face("georgia", "Georgia", "Georgia", "Georgia", "Georgia, 'Times New Roman', serif", "serif",
                    "Warm serif made for reading on screen."),
            new Face("cambria", "Cambria", "Cambria", "Cambria", "Cambria, Caladea, Georgia, 'Times New Roman', serif", "serif",
                    "Sturdy serif that prints and reads well."),
            new Face("garamond", "Garamond", "Garamond", "Garamond", "Garamond, 'EB Garamond', 'Palatino Linotype', Georgia, serif", "serif",
                    "Elegant book face, light on the page."),
            new Face("palatino", "Palatino", "Palatino Linotype", "Palatino Linotype",
                    "'Palatino Linotype', Palatino, 'Book Antiqua', Georgia, serif", "serif",
                    "Classic with a calligraphic feel."),
            new Face("mono", "Mono", "Courier New", "Courier New", "ui-monospace, 'SFMono-Regular', Menlo, Consolas, monospace", "mono",
                    "Technical, every character the same width."),
            new Face("consolas", "Consolas", "Consolas", "Consolas", "Consolas, 'Lucida Console', Menlo, 'DejaVu Sans Mono', monospace", "mono",
                    "A modern coding face, easier on the eyes than Courier."));

    private static final Face DEFAULT = ALL.get(0);

    /** The ids in the order the app lists them. */
    public static List<String> ids() {
        return ALL.stream().map(Face::id).toList();
    }

    /**
     * Finds a typeface from an id or from the name a person might use ("Georgia", "times new roman", "century gothic",
     * "Courier"). Empty when nothing matches.
     */
    public static Optional<Face> find(String value) {
        if (value == null) {
            return Optional.empty();
        }
        String v = squash(value);
        if (v.isEmpty()) {
            return Optional.empty();
        }
        for (Face f : ALL) {
            if (squash(f.id()).equals(v) || squash(f.label()).equals(v) || squash(f.word()).equals(v)) {
                return Optional.of(f);
            }
        }
        return switch (v) {
            case "arial", "helvetica", "sansserif", "modern" -> byId("sans");
            case "times", "timesnewroman", "classic", "formal" -> byId("serif");
            case "courier", "couriernew", "monospace", "technical" -> byId("mono");
            case "segoeui" -> byId("segoe");
            case "trebuchetms" -> byId("trebuchet");
            case "centurygothic", "gothic", "geometric" -> byId("century");
            case "bookantiqua", "palatinolinotype" -> byId("palatino");
            case "lucidaconsole" -> byId("consolas");
            default -> Optional.empty();
        };
    }

    /** The typeface for a stored value. Anything unknown, or empty, is the default sans. */
    public static Face of(String value) {
        return find(value).orElse(DEFAULT);
    }

    /** True when the value names a typeface this service knows. */
    public static boolean known(String value) {
        return find(value).isPresent();
    }

    /** The standard PDF face index: 0 sans, 2 serif, 4 mono. Add one for bold. */
    public static int base(String value) {
        return switch (of(value).base()) {
            case "serif" -> 2;
            case "mono" -> 4;
            default -> 0;
        };
    }

    /** The ids as one line for the model. */
    public static String forModel() {
        return String.join(", ", ids());
    }

    private static Optional<Face> byId(String id) {
        return ALL.stream().filter(f -> f.id().equals(id)).findFirst();
    }

    private static String squash(String s) {
        return s.strip().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }
}
