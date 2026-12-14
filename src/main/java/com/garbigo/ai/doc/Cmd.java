package com.garbigo.ai.doc;

/**
 * One thing to draw on a page. Positions are in points from the top left corner. Colours are 0xRRGGBB, or -1 for none.
 * The page layout produces a list of these, and the PDF, SVG and picture writers each draw the same list.
 */
public sealed interface Cmd permits Cmd.Txt, Cmd.Box, Cmd.Ln, Cmd.Poly {

    /** Text with its baseline at y. Font is 0 sans, 1 sans bold, 2 serif, 3 serif bold, 4 mono, 5 mono bold. */
    record Txt(double x, double y, String s, int font, double size, int color) implements Cmd {
    }

    /** A rectangle with optional rounded corners. */
    record Box(double x, double y, double w, double h, int fill, int stroke, double strokeWidth, double radius) implements Cmd {
    }

    record Ln(double x1, double y1, double x2, double y2, int color, double width) implements Cmd {
    }

    /** A closed shape when fill is set, otherwise an open line through the points. */
    record Poly(double[] pts, int fill, int stroke, double strokeWidth) implements Cmd {
    }
}
