package com.garbigo.ai.doc;

import com.garbigo.ai.exception.DocumentException;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Turns a stored document into a file of any supported format. This is the one entry point the service uses. */
public final class DocumentRenderer {

    /** A finished file. */
    public record Rendered(byte[] bytes, String mime, String fileName, DocFormat format) {
    }

    private DocumentRenderer() {
    }

    /** The formats this server can produce right now. Pictures need Java font support. */
    public static List<DocFormat> available() {
        boolean graphics = AwtSupport.available();
        List<DocFormat> out = new ArrayList<>();
        for (DocFormat f : DocFormat.values()) {
            if (!f.needsGraphics() || graphics) {
                out.add(f);
            }
        }
        return out;
    }

    public static boolean graphics() {
        return AwtSupport.available();
    }

    public static Rendered render(DocSpec spec, Design design, DocFormat format) {
        if (format.needsGraphics() && !AwtSupport.available()) {
            throw new DocumentException("This server cannot draw " + format.label() + " files right now. Pick PDF, Word, Excel, HTML or SVG instead.", 422);
        }
        try {
            byte[] bytes = switch (format) {
                case PDF -> PdfRenderer.render(new Layouter(design, spec, TextMetrics.STANDARD, true).layout(), spec, design);
                case DOCX -> DocxRenderer.render(spec, design);
                case XLSX -> XlsxRenderer.render(spec, design);
                case CSV -> TextRenderers.csv(spec);
                case HTML -> HtmlRenderer.render(spec, design);
                case MD -> TextRenderers.markdown(spec);
                case TXT -> TextRenderers.text(spec);
                case JSON -> TextRenderers.json(spec);
                case SVG -> SvgRenderer.document(new Layouter(design, spec, TextMetrics.STANDARD, false).layout())
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8);
                case PNG -> {
                    AwtSupport.Metrics m = new AwtSupport.Metrics();
                    yield ImageRenderer.png(ImageRenderer.draw(new Layouter(design, spec, m, false).layout(), 0, 2.0, m));
                }
                case JPG -> {
                    AwtSupport.Metrics m = new AwtSupport.Metrics();
                    yield ImageRenderer.jpg(ImageRenderer.draw(new Layouter(design, spec, m, false).layout(), 0, 2.0, m));
                }
            };
            return new Rendered(bytes, format.mime(), fileName(spec, format), format);
        } catch (DocumentException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new DocumentException("Could not build the " + format.label() + " file: " + e.getClass().getSimpleName(), 500, e);
        }
    }

    /** How many pages the PDF will have. Also proves the document lays out, so a bad one fails when it is made. */
    public static int pageCount(DocSpec spec, Design design) {
        return new Layouter(design, spec, TextMetrics.STANDARD, true).layout().pages().size();
    }

    /** The first page as a small picture for the chat card. Null when the server cannot draw pictures. */
    public static byte[] preview(DocSpec spec, Design design, int widthPx) {
        if (!AwtSupport.available()) {
            return null;
        }
        try {
            AwtSupport.Metrics m = new AwtSupport.Metrics();
            Layouter.Result layout = new Layouter(design, spec, m, true).layout();
            double scale = Math.max(0.5, Math.min(2.5, widthPx / layout.width()));
            BufferedImage img = ImageRenderer.draw(layout, 0, scale, m);
            return ImageRenderer.png(img);
        } catch (RuntimeException e) {
            return null;
        }
    }

    static String fileName(DocSpec spec, DocFormat format) {
        String base = spec.fileName() == null || spec.fileName().isBlank() ? "document" : spec.fileName();
        String lower = base.toLowerCase(Locale.ROOT);
        for (DocFormat f : DocFormat.values()) {
            if (lower.endsWith("." + f.ext())) {
                base = base.substring(0, base.length() - f.ext().length() - 1);
                break;
            }
        }
        return base + "." + format.ext();
    }
}
