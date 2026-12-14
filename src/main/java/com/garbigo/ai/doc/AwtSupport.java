package com.garbigo.ai.doc;

import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Java's own drawing, used for the picture formats and for previews. It needs fonts on the machine. When a server has
 * none, {@link #available()} says so and everything else keeps working; only pictures are left out.
 */
final class AwtSupport {

    private static volatile Boolean ok;

    private AwtSupport() {
    }

    static {
        System.setProperty("java.awt.headless", "true");
    }

    static boolean available() {
        Boolean known = ok;
        if (known != null) {
            return known;
        }
        synchronized (AwtSupport.class) {
            if (ok == null) {
                try {
                    BufferedImage probe = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
                    Graphics2D g = probe.createGraphics();
                    g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 10));
                    boolean works = g.getFontMetrics().stringWidth("Garbigo") > 0;
                    g.dispose();
                    ok = works;
                } catch (Throwable e) {
                    ok = false;
                }
            }
            return ok;
        }
    }

    /** Text widths from Java's own fonts, which is what the picture writer draws with. */
    static final class Metrics implements TextMetrics {

        private static final FontRenderContext CONTEXT = new FontRenderContext(new AffineTransform(), true, true);
        private final ConcurrentHashMap<Integer, Font> fonts = new ConcurrentHashMap<>();

        Font font(int index) {
            return fonts.computeIfAbsent(index, i -> {
                String family = switch (i / 2) {
                    case 1 -> Font.SERIF;
                    case 2 -> Font.MONOSPACED;
                    default -> Font.SANS_SERIF;
                };
                return new Font(family, i % 2 == 1 ? Font.BOLD : Font.PLAIN, 100);
            });
        }

        @Override
        public double width(String text, int font, double size) {
            if (text.isEmpty()) {
                return 0;
            }
            return font(font).getStringBounds(text, CONTEXT).getWidth() * size / 100.0;
        }
    }

    static void quality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    }
}
