package com.garbigo.ai.mail;

import com.garbigo.ai.doc.Design;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Builds the HTML and the plain text of an email. The HTML uses tables and inline styles only, because that is what
 * mail programs agree on, and it carries a plain text twin for the ones that do not show HTML. The colours come from a
 * document design, so an email can match the document attached to it. There are four layouts: letter, document, report
 * and notice. Nothing in an email is loaded from the internet.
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
        String page = col(dark ? Design.mix(d.paper(), 0x000000, 0.35) : Design.mix(accent, 0xFFFFFF, 0.93));
        String card = col(dark ? d.paper() : 0xFFFFFF);
        String ink = col(d.ink());
        String muted = col(d.muted());
        String rule = col(d.rule());
        String tint = col(d.tint());
        String onBand = col(Design.luminance(band) > 0.5 ? 0x14231C : 0xFFFFFF);
        String font = switch (d.font()) {
            case "serif" -> "Georgia, 'Times New Roman', serif";
            case "mono" -> "'SFMono-Regular', Consolas, 'Courier New', monospace";
            default -> "'Segoe UI', Roboto, Helvetica, Arial, sans-serif";
        };

        StringBuilder sb = new StringBuilder(8192);
        sb.append("<!DOCTYPE html><html lang=\"en\"><head><meta charset=\"utf-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
                .append("<meta name=\"color-scheme\" content=\"").append(dark ? "dark" : "light").append("\">")
                .append("<title>").append(esc(c.subject())).append("</title>")
                .append("<style>@media only screen and (max-width:620px){.wrap{padding:12px 8px !important}.pad{padding-left:22px !important;padding-right:22px !important}}</style>")
                .append("</head><body style=\"margin:0;padding:0;background:").append(page).append(";\">");
        sb.append("<div style=\"display:none;max-height:0;overflow:hidden;opacity:0;color:").append(page).append(";\">")
                .append(esc(preheader(c))).append("</div>");
        sb.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"background:").append(page).append(";\"><tr><td align=\"center\" class=\"wrap\" style=\"padding:28px 12px;\">");
        sb.append("<!--[if mso]><table role=\"presentation\" width=\"600\" align=\"center\"><tr><td><![endif]-->");
        sb.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"max-width:600px;margin:0 auto;background:").append(card)
                .append(";border:1px solid ").append(rule).append(";border-radius:16px;overflow:hidden;\">");

        // header
        if (template.equals("letter")) {
            sb.append("<tr><td class=\"pad\" style=\"padding:26px 40px 0 40px;font-family:").append(font).append(";\">")
                    .append("<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\"><tr>");
            if (c.logo()) {
                sb.append("<td valign=\"middle\" style=\"padding-right:12px;\">").append(logoImg(46, null)).append("</td>");
            }
            sb.append("<td valign=\"middle\" style=\"font-family:").append(font).append(";font-size:13px;font-weight:700;letter-spacing:2px;text-transform:uppercase;color:")
                    .append(col(accent)).append(";\">").append(esc(c.brand())).append("</td></tr></table>")
                    .append("<div style=\"height:3px;width:44px;background:").append(col(accent)).append(";margin-top:12px;border-radius:2px;\"></div></td></tr>");
            if (!blank(c.heading())) {
                sb.append("<tr><td class=\"pad\" style=\"padding:20px 40px 0 40px;font-family:").append(font).append(";font-size:22px;line-height:1.3;font-weight:700;color:")
                        .append(ink).append(";\">").append(esc(c.heading())).append("</td></tr>");
            }
        } else {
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
            sb.append("<tr><td class=\"pad\" style=\"background:").append(col(band)).append(";padding:30px 40px 28px 40px;font-family:").append(font).append(";color:").append(onBand).append(";\">")
                    .append("<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\"><tr>");
            if (c.logo()) {
                sb.append("<td valign=\"middle\" style=\"padding-right:12px;\">").append(logoImg(44, onBand)).append("</td>");
            }
            sb.append("<td valign=\"middle\" style=\"font-family:").append(font).append(";font-size:11px;font-weight:700;letter-spacing:2px;text-transform:uppercase;color:")
                    .append(onBand).append(";\">").append(esc(c.brand())).append("  ·  ").append(kicker).append("</td></tr></table>")
                    .append("<div style=\"font-size:26px;line-height:1.25;font-weight:800;margin-top:14px;\">").append(esc(blank(c.heading()) ? c.subject() : c.heading())).append("</div></td></tr>");
        }

        // body
        sb.append("<tr><td class=\"pad\" style=\"padding:22px 40px 8px 40px;font-family:").append(font).append(";font-size:15.5px;line-height:1.65;color:").append(ink).append(";\">");
        sb.append(bodyHtml(c.body(), ink, col(accent)));
        sb.append("</td></tr>");

        // key facts
        if (c.details() != null && !c.details().isEmpty()) {
            sb.append("<tr><td class=\"pad\" style=\"padding:6px 40px 10px 40px;\"><table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"border:1px solid ")
                    .append(rule).append(";border-radius:12px;background:").append(tint).append(";\">");
            for (int i = 0; i < c.details().size(); i++) {
                String line = c.details().get(i);
                int cut = line.indexOf(':');
                String label = cut > 0 ? line.substring(0, cut).strip() : "";
                String value = cut > 0 ? line.substring(cut + 1).strip() : line;
                String border = i < c.details().size() - 1 ? "border-bottom:1px solid " + rule + ";" : "";
                sb.append("<tr><td width=\"38%\" valign=\"top\" style=\"padding:11px 16px;").append(border).append("font-family:").append(font)
                        .append(";font-size:12px;letter-spacing:.4px;text-transform:uppercase;color:").append(muted).append(";\">").append(esc(label))
                        .append("</td><td valign=\"top\" style=\"padding:11px 16px;").append(border).append("font-family:").append(font)
                        .append(";font-size:14.5px;font-weight:700;color:").append(ink).append(";\">").append(linkify(esc(value), col(accent))).append("</td></tr>");
            }
            sb.append("</table></td></tr>");
        }

        // attachments
        if (c.attachments() != null && !c.attachments().isEmpty()) {
            sb.append("<tr><td class=\"pad\" style=\"padding:10px 40px 6px 40px;font-family:").append(font).append(";\">")
                    .append("<div style=\"font-size:11px;font-weight:700;letter-spacing:1px;text-transform:uppercase;color:").append(muted).append(";margin-bottom:8px;\">Attached</div>");
            for (Attached a : c.attachments()) {
                sb.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"border:1px solid ").append(rule)
                        .append(";border-radius:12px;margin-bottom:8px;\"><tr>")
                        .append("<td width=\"58\" style=\"padding:10px 0 10px 12px;\"><div style=\"width:46px;height:46px;line-height:46px;text-align:center;border-radius:10px;background:")
                        .append(col(accent)).append(";color:").append(col(Design.luminance(accent) > 0.5 ? 0x14231C : 0xFFFFFF))
                        .append(";font-family:").append(font).append(";font-size:12px;font-weight:800;letter-spacing:.5px;\">").append(esc(a.kind().toUpperCase(Locale.ROOT))).append("</div></td>")
                        .append("<td style=\"padding:10px 14px;font-family:").append(font).append(";\"><div style=\"font-size:14.5px;font-weight:700;color:").append(ink)
                        .append(";word-break:break-all;\">").append(esc(a.name())).append("</div><div style=\"font-size:12.5px;color:").append(muted).append(";\">")
                        .append(size(a.size())).append("</div></td></tr></table>");
            }
            sb.append("</td></tr>");
        }

        // sign off
        if (!blank(c.signature())) {
            sb.append("<tr><td class=\"pad\" style=\"padding:8px 40px 8px 40px;font-family:").append(font).append(";font-size:15px;line-height:1.6;color:").append(ink).append(";\">")
                    .append(esc(c.signature()).replace("\n", "<br>")).append("</td></tr>");
        }

        // footer
        sb.append("<tr><td class=\"pad\" style=\"padding:20px 40px 26px 40px;font-family:").append(font).append(";\">")
                .append("<div style=\"border-top:1px solid ").append(rule).append(";padding-top:16px;font-size:12.5px;line-height:1.6;color:").append(muted).append(";\">");
        if (c.logo()) {
            sb.append("<div style=\"margin-bottom:8px;\">").append(logoImg(24, null)).append("</div>");
        }
        sb.append("Sent with Garbigo AI on behalf of <strong style=\"color:").append(ink).append(";\">").append(esc(c.senderName())).append("</strong>");
        if (!blank(c.senderEmail())) {
            sb.append(" (").append(esc(c.senderEmail())).append(")");
        }
        sb.append(". You can reply to this email.");
        if (!blank(c.footerNote())) {
            sb.append("<br>").append(esc(c.footerNote()));
        }
        if (!blank(c.supportEmail())) {
            sb.append("<br>Need help? ").append(esc(c.supportEmail()));
        }
        sb.append("</div></td></tr></table>");
        sb.append("<!--[if mso]></td></tr></table><![endif]-->");
        sb.append("</td></tr></table></body></html>");
        return sb.toString();
    }

    /** The logo, pointing at the picture that travels inside the email. A ring in the band colour keeps it visible on a coloured band. */
    private static String logoImg(int size, String ring) {
        return "<img src=\"cid:" + BrandLogo.CID + "\" width=\"" + size + "\" height=\"" + size + "\" alt=\"Garbigo\" style=\"display:block;width:" + size
                + "px;height:" + size + "px;border:" + (ring == null ? "0" : "2px solid " + ring) + ";border-radius:" + Math.round(size * 0.24) + "px;\">";
    }

    /** Paragraphs, bullet lists, bold and links from a few plain text habits. */
    private static String bodyHtml(String body, String ink, String accent) {
        StringBuilder out = new StringBuilder();
        List<String> bullets = new ArrayList<>();
        for (String block : (body == null ? "" : body).replace("\r", "").split("\n\\s*\n")) {
            String b = block.strip();
            if (b.isEmpty()) {
                continue;
            }
            List<String> lines = List.of(b.split("\n"));
            boolean allBullets = lines.stream().allMatch(l -> l.strip().matches("^([-*•]|\\d+[.)])\\s+.*"));
            if (allBullets) {
                boolean ordered = lines.get(0).strip().matches("^\\d+[.)]\\s+.*");
                out.append(ordered ? "<ol" : "<ul").append(" style=\"margin:0 0 16px 0;padding-left:22px;\">");
                for (String l : lines) {
                    out.append("<li style=\"margin:0 0 5px 0;\">").append(inline(l.strip().replaceFirst("^([-*•]|\\d+[.)])\\s+", ""), accent)).append("</li>");
                }
                out.append(ordered ? "</ol>" : "</ul>");
            } else {
                out.append("<p style=\"margin:0 0 16px 0;\">").append(inline(b, accent).replace("\n", "<br>")).append("</p>");
            }
        }
        bullets.clear();
        return out.toString();
    }

    private static String inline(String text, String accent) {
        String[] parts = text.split("\\*\\*", -1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            String e = linkify(esc(parts[i]), accent);
            sb.append(i % 2 == 1 ? "<strong>" + e + "</strong>" : e);
        }
        return sb.toString();
    }

    /** Turns web addresses into links that show the address itself, so a link can never say one thing and go elsewhere. */
    private static String linkify(String escaped, String accent) {
        Matcher m = URL.matcher(escaped);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String url = m.group();
            String tail = "";
            while (!url.isEmpty() && ".,;:!?)".indexOf(url.charAt(url.length() - 1)) >= 0) {
                tail = url.charAt(url.length() - 1) + tail;
                url = url.substring(0, url.length() - 1);
            }
            m.appendReplacement(sb, Matcher.quoteReplacement("<a href=\"" + url + "\" style=\"color:" + accent + ";text-decoration:underline;\">" + url + "</a>" + tail));
        }
        m.appendTail(sb);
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

    static String esc(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            switch (ch) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                default -> {
                    if (ch >= 0x20 || ch == '\n' || ch == '\t') {
                        sb.append(ch);
                    }
                }
            }
        }
        return sb.toString();
    }
}
