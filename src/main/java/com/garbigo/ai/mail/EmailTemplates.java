package com.garbigo.ai.mail;

import com.garbigo.ai.doc.Design;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Builds the HTML and the plain text of an email. The HTML is not written here: each layout is a file in
 * {@code src/main/resources/templates/email} (letter, document, report, notice) made of small parts in its
 * {@code partials} folder, filled in by {@link MailTemplateEngine}. The markup uses tables and inline styles only, because
 * that is what mail programs agree on, and every email carries a plain text twin for the ones that do not show HTML. The
 * colours come from a document design, so an email can match the document attached to it. The only picture is the logo,
 * which travels inside the email. Nothing is loaded from the internet.
 */
public final class EmailTemplates {

    public static final List<String> TEMPLATES = List.of("letter", "document", "report", "notice");

    private static final Pattern URL = Pattern.compile("https?://[^\\s<>\"']+");

    /** A file on the email. */
    public record Attached(String name, String kind, long size) {
    }

    /** Everything an email needs. Text fields are plain text: the template escapes them. */
    public record Content(
            String template,
            String subject,
            String heading,
            String body,
            List<String> details,
            String tone,
            String senderName,
            String senderEmail,
            String brand,
            String supportEmail,
            String footerNote,
            String signature,
            List<Attached> attachments,
            boolean logo) {
    }

    public record Built(String html, String text) {
    }

    private EmailTemplates() {
    }

    public static Built build(Content c, Design design) {
        return new Built(html(c, design), text(c));
    }

    // HTML

    /** Fills the template file for the chosen layout. The markup lives in src/main/resources/templates/email. */
    private static String html(Content c, Design d) {
        boolean dark = d.dark();
        String template = TEMPLATES.contains(c.template()) ? c.template() : "letter";
        int accent = d.accent();
        int toneColor = switch (c.tone() == null ? "" : c.tone()) {
            case "success" -> 0x15803D;
            case "warning" -> 0xB45309;
            case "danger" -> 0xB91C1C;
            default -> accent;
        };
        int band = template.equals("notice") ? toneColor : accent;
        String kicker = switch (template) {
            case "document" -> "Document";
            case "report" -> "Report";
            default -> switch (c.tone() == null ? "" : c.tone()) {
                case "success" -> "All good";
                case "warning" -> "Attention";
                case "danger" -> "Important";
                default -> "Notice";
            };
        };
        String accentHex = col(accent);

        Map<String, Object> v = new LinkedHashMap<>();
        v.put("colorScheme", dark ? "dark" : "light");
        v.put("page", col(dark ? Design.mix(d.paper(), 0x000000, 0.35) : Design.mix(accent, 0xFFFFFF, 0.93)));
        v.put("card", col(dark ? d.paper() : 0xFFFFFF));
        v.put("ink", col(d.ink()));
        v.put("muted", col(d.muted()));
        v.put("rule", col(d.rule()));
        v.put("tint", col(d.tint()));
        v.put("accent", accentHex);
        v.put("accentInk", col(Design.luminance(accent) > 0.5 ? 0x14231C : 0xFFFFFF));
        v.put("band", col(band));
        v.put("onBand", col(Design.luminance(band) > 0.5 ? 0x14231C : 0xFFFFFF));
        v.put("font", switch (d.font()) {
            case "serif" -> "Georgia, 'Times New Roman', serif";
            case "mono" -> "'SFMono-Regular', Consolas, 'Courier New', monospace";
            default -> "'Segoe UI', Roboto, Helvetica, Arial, sans-serif";
        });
        v.put("subject", c.subject());
        v.put("preheader", preheader(c));
        v.put("brand", c.brand());
        v.put("kicker", kicker);
        v.put("heading", blank(c.heading()) ? "" : c.heading());
        v.put("headingOrSubject", blank(c.heading()) ? c.subject() : c.heading());
        v.put("logo", c.logo());
        v.put("logoCid", BrandLogo.CID);
        v.put("bodyHtml", bodyHtml(c.body(), accentHex));
        v.put("senderName", c.senderName());
        v.put("senderEmail", blank(c.senderEmail()) ? "" : c.senderEmail());
        v.put("footerNote", blank(c.footerNote()) ? "" : c.footerNote());
        v.put("supportEmail", blank(c.supportEmail()) ? "" : c.supportEmail());
        v.put("signature", blank(c.signature()) ? "" : c.signature());
        v.put("signatureHtml", blank(c.signature()) ? "" : MailTemplateEngine.escape(c.signature()).replace("\n", "<br>"));

        List<Map<String, Object>> details = new ArrayList<>();
        List<String> lines = c.details() == null ? List.of() : c.details();
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            int cut = line.indexOf(':');
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("label", cut > 0 ? line.substring(0, cut).strip() : "");
            row.put("valueHtml", linkify(cut > 0 ? line.substring(cut + 1).strip() : line, accentHex));
            row.put("last", i == lines.size() - 1);
            details.add(row);
        }
        v.put("details", details);

        List<Map<String, Object>> files = new ArrayList<>();
        if (c.attachments() != null) {
            for (Attached a : c.attachments()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("kind", a.kind().toUpperCase(Locale.ROOT));
                row.put("name", a.name());
                row.put("size", size(a.size()));
                files.add(row);
            }
        }
        v.put("attachments", files);
        return MailTemplateEngine.render(template, v);
    }

    /** Paragraphs, bullet lists, bold and links from a few plain text habits. */
    private static String bodyHtml(String body, String accent) {
        StringBuilder out = new StringBuilder();
        for (String block : (body == null ? "" : body).replace("\r", "").split("\n\\s*\n")) {
            String b = block.strip();
            if (b.isEmpty()) {
                continue;
            }
            List<String> lines = List.of(b.split("\n"));
            boolean allBullets = lines.stream().allMatch(l -> l.strip().matches("^([-*\u2022]|\\d+[.)])\\s+.*"));
            if (allBullets) {
                boolean ordered = lines.get(0).strip().matches("^\\d+[.)]\\s+.*");
                List<Map<String, Object>> items = new ArrayList<>();
                for (String l : lines) {
                    items.add(Map.of("html", inline(l.strip().replaceFirst("^([-*\u2022]|\\d+[.)])\\s+", ""), accent)));
                }
                out.append(MailTemplateEngine.render("partials/list", Map.of("tag", ordered ? "ol" : "ul", "items", items)));
            } else {
                out.append(MailTemplateEngine.render("partials/paragraph", Map.of("html", inline(b, accent).replace("\n", "<br>"))));
            }
        }
        return out.toString();
    }

    /** Bold between double stars, and web addresses as links. Everything else is made safe. */
    private static String inline(String text, String accent) {
        String[] parts = text.split("\\*\\*", -1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            String html = linkify(parts[i], accent);
            sb.append(i % 2 == 1 ? MailTemplateEngine.render("partials/strong", Map.of("html", html)) : html);
        }
        return sb.toString();
    }

    /** Turns web addresses into links that show the address itself, so a link can never say one thing and go elsewhere. */
    private static String linkify(String plain, String accent) {
        Matcher m = URL.matcher(plain);
        StringBuilder sb = new StringBuilder();
        int last = 0;
        while (m.find()) {
            String url = m.group();
            String tail = "";
            while (!url.isEmpty() && ".,;:!?)".indexOf(url.charAt(url.length() - 1)) >= 0) {
                tail = url.charAt(url.length() - 1) + tail;
                url = url.substring(0, url.length() - 1);
            }
            sb.append(MailTemplateEngine.escape(plain.substring(last, m.start())));
            sb.append(MailTemplateEngine.render("partials/link", Map.of("url", url, "accent", accent)));
            sb.append(MailTemplateEngine.escape(tail));
            last = m.end();
        }
        sb.append(MailTemplateEngine.escape(plain.substring(last)));
        return sb.toString();
    }

    // plain text

    private static String text(Content c) {
        StringBuilder sb = new StringBuilder();
        if (!blank(c.heading())) {
            sb.append(c.heading()).append("\n\n");
        }
        sb.append(c.body() == null ? "" : c.body().replace("**", "").strip()).append("\n");
        if (c.details() != null && !c.details().isEmpty()) {
            sb.append("\n");
            for (String d : c.details()) {
                sb.append(d).append("\n");
            }
        }
        if (c.attachments() != null && !c.attachments().isEmpty()) {
            sb.append("\nAttached:\n");
            for (Attached a : c.attachments()) {
                sb.append("  ").append(a.name()).append(" (").append(size(a.size())).append(")\n");
            }
        }
        if (!blank(c.signature())) {
            sb.append("\n").append(c.signature().strip()).append("\n");
        }
        sb.append("\n--\nSent with Garbigo AI on behalf of ").append(c.senderName());
        if (!blank(c.senderEmail())) {
            sb.append(" (").append(c.senderEmail()).append(")");
        }
        sb.append(". You can reply to this email.\n");
        if (!blank(c.footerNote())) {
            sb.append(c.footerNote()).append("\n");
        }
        if (!blank(c.supportEmail())) {
            sb.append("Need help? ").append(c.supportEmail()).append("\n");
        }
        return sb.toString();
    }

    // helpers

    private static String preheader(Content c) {
        String t = (c.body() == null ? "" : c.body()).replace("**", "").replaceAll("\\s+", " ").strip();
        return t.length() > 110 ? t.substring(0, 110) : t;
    }

    private static String size(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return String.format(Locale.ROOT, "%.0f KB", bytes / 1024.0);
        }
        return String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    private static String col(int rgb) {
        return Design.hex(rgb);
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
