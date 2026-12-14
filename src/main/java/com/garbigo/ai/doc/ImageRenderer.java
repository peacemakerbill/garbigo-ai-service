package com.garbigo.ai.doc;

import com.garbigo.ai.exception.DocumentException;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;

/** Draws laid out pages as PNG or JPG pictures. */
final class ImageRenderer {

    /** The tallest picture that is made, in pixels. */
    static final int MAX_HEIGHT = 16000;

    private ImageRenderer() {
    }

    /** The first page, or the whole tall page, as a picture. scale 2 gives about 1190 pixels across an A4 page. */
    static BufferedImage draw(Layouter.Result layout, int pageIndex, double scale, AwtSupport.Metrics metrics) {
        int w = (int) Math.round(layout.width() * scale);
        int h = (int) Math.round(layout.height() * scale);
        if (h > MAX_HEIGHT) {
            throw new DocumentException("This document is too long to be one picture. Choose PDF, Word or another format.");
        }
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            AwtSupport.quality(g);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, w, h);
            g.scale(scale, scale);
            paint(g, layout.pages().get(pageIndex), metrics);
        } finally {
            g.dispose();
        }
        return img;
    }

    /** Draws commands onto a ready graphics surface. Used for pictures and for charts inside Word files. */
    static void paint(Graphics2D g, List<Cmd> cmds, AwtSupport.Metrics metrics) {
        for (Cmd c : cmds) {
            switch (c) {
                case Cmd.Box b -> {
                    RoundRectangle2D.Double shape = new RoundRectangle2D.Double(b.x(), b.y(), b.w(), b.h(),
                            b.radius() * 2, b.radius() * 2);
                    if (b.fill() >= 0) {
                        g.setColor(new Color(b.fill()));
                        g.fill(shape);
                    }
                    if (b.stroke() >= 0 && b.strokeWidth() > 0) {
                        g.setColor(new Color(b.stroke()));
                        g.setStroke(new BasicStroke((float) b.strokeWidth()));
                        g.draw(shape);
                    }
                }
                case Cmd.Ln l -> {
                    g.setColor(new Color(l.color()));
                    g.setStroke(new BasicStroke((float) l.width()));
                    g.draw(new java.awt.geom.Line2D.Double(l.x1(), l.y1(), l.x2(), l.y2()));
                }
                case Cmd.Poly p -> {
                    double[] a = p.pts();
                    if (a.length < 4) {
                        break;
                    }
                    Path2D.Double path = new Path2D.Double();
                    path.moveTo(a[0], a[1]);
                    for (int i = 2; i + 1 < a.length; i += 2) {
                        path.lineTo(a[i], a[i + 1]);
                    }
                    if (p.fill() >= 0) {
                        path.closePath();
                        g.setColor(new Color(p.fill()));
                        g.fill(path);
                    }
                    if (p.stroke() >= 0 && p.strokeWidth() > 0) {
                        g.setColor(new Color(p.stroke()));
                        g.setStroke(new BasicStroke((float) p.strokeWidth(), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        g.draw(path);
                    }
                }
                case Cmd.Txt t -> {
                    if (t.s().isEmpty()) {
                        break;
                    }
                    g.setColor(new Color(t.color()));
                    g.setFont(metrics.font(t.font()).deriveFont((float) t.size()));
                    g.drawString(t.s(), (float) t.x(), (float) t.y());
                }
            }
        }
    }

    static byte[] png(BufferedImage img) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(img, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static byte[] jpg(BufferedImage img) {
        try {
            ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(0.92f);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (MemoryCacheImageOutputStream stream = new MemoryCacheImageOutputStream(out)) {
                writer.setOutput(stream);
                writer.write(null, new IIOImage(img, null, null), param);
            } finally {
                writer.dispose();
            }
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
