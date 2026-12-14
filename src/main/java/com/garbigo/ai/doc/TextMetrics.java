package com.garbigo.ai.doc;

/** Measures text so the layout can wrap it. */
public interface TextMetrics {

    /** The width of the text in points, at this font (see {@link Cmd.Txt}) and size. */
    double width(String text, int font, double size);

    /** The metrics of the standard PDF fonts. They need no font files and give the same answer everywhere. */
    TextMetrics STANDARD = (text, font, size) -> {
        int total = 0;
        for (int i = 0; i < text.length(); i++) {
            total += PdfFonts.width(font, PdfFonts.code(text.charAt(i)));
        }
        return total * size / 1000.0;
    };
}
