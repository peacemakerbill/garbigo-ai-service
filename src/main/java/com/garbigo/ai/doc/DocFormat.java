package com.garbigo.ai.doc;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** The file formats a document can be turned into. */
public enum DocFormat {
    PDF("pdf", "application/pdf", "PDF", false),
    DOCX("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "Word", false),
    XLSX("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Excel", false),
    CSV("csv", "text/csv; charset=utf-8", "CSV", false),
    HTML("html", "text/html; charset=utf-8", "Web page", false),
    MD("md", "text/markdown; charset=utf-8", "Markdown", false),
    TXT("txt", "text/plain; charset=utf-8", "Text", false),
    JSON("json", "application/json", "JSON", false),
    SVG("svg", "image/svg+xml", "SVG picture", false),
    PNG("png", "image/png", "PNG picture", true),
    JPG("jpg", "image/jpeg", "JPG picture", true);

    private final String ext;
    private final String mime;
    private final String label;
    private final boolean needsGraphics;

    DocFormat(String ext, String mime, String label, boolean needsGraphics) {
        this.ext = ext;
        this.mime = mime;
        this.label = label;
        this.needsGraphics = needsGraphics;
    }

    public String ext() {
        return ext;
    }

    public String mime() {
        return mime;
    }

    public String label() {
        return label;
    }

    /** True for the formats that need the server's Java graphics support (fonts) to draw. */
    public boolean needsGraphics() {
        return needsGraphics;
    }

    public static Optional<DocFormat> of(String text) {
        if (text == null) {
            return Optional.empty();
        }
        String k = text.strip().toLowerCase(Locale.ROOT).replace(".", "");
        return switch (k) {
            case "word", "doc" -> Optional.of(DOCX);
            case "excel", "xls" -> Optional.of(XLSX);
            case "jpeg" -> Optional.of(JPG);
            case "markdown" -> Optional.of(MD);
            case "text" -> Optional.of(TXT);
            case "web", "htm" -> Optional.of(HTML);
            default -> List.of(values()).stream().filter(f -> f.ext.equals(k)).findFirst();
        };
    }
}
