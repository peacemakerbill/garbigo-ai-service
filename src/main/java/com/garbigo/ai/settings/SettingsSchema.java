package com.garbigo.ai.settings;

import com.garbigo.ai.constant.Roles;
import com.garbigo.ai.doc.Design;
import com.garbigo.ai.doc.DocFormat;
import com.garbigo.ai.doc.Designs;
import com.garbigo.ai.doc.Typefaces;
import com.garbigo.ai.exception.ApiException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Every setting the assistant has, for people and for administrators, and the rules for checking a change. */
public final class SettingsSchema {

    private static final List<String> ROLES = new ArrayList<>(new TreeSet<>(Roles.ALL));
    private static final List<String> THEMES = Designs.presets().stream().map(Designs.Preset::id).toList();
    private static final List<String> FORMATS = java.util.Arrays.stream(DocFormat.values()).map(DocFormat::ext).toList();
    private static final List<String> FONTS = fonts();
    private static final List<String> LAYOUTS = List.of("", Design.BAND, Design.PLAIN, Design.CENTERED);
    private static final List<String> TABLES = List.of("", Design.FILLED, Design.RULED, Design.GRID);
    private static final List<String> ORIENTATIONS = List.of("", "portrait", "landscape");
    private static final List<String> PROVIDERS = List.of("auto", "anthropic", "openai", "deepseek", "grok", "custom");
    private static final List<String> FALLBACKS = List.of("none", "anthropic", "openai", "deepseek", "grok", "custom");
    private static final List<String> TEMPLATES = List.of("letter", "document", "report", "notice");

    public static final List<SettingField> USER = List.of(
            // documents
            SettingField.choice("doc.theme", "Documents", "Document style", "The look used for reports and documents unless you ask for another.", "garbigo", THEMES),
            SettingField.color("doc.accent", "Documents", "Accent colour", "Overrides the colour of the chosen style. Leave empty to keep the style's own."),
            SettingField.choice("doc.font", "Documents", "Typeface", "Sans is modern, serif is formal, mono is technical, and the named ones are those fonts in Word, Excel, web pages and emails. PDF and pictures use the nearest standard face. Empty keeps the style's own.", "", FONTS),
            SettingField.choice("doc.layout", "Documents", "Title layout", "How the top of a document looks.", "", LAYOUTS),
            SettingField.choice("doc.tableLook", "Documents", "Table look", "Filled header, ruled lines or a full grid.", "", TABLES),
            SettingField.choice("doc.orientation", "Documents", "Page direction", "Portrait suits text, landscape suits wide tables.", "", ORIENTATIONS),
            SettingField.bool("doc.cover", "Documents", "Cover page", "Start documents with a cover page.", false),
            SettingField.bool("doc.pageNumbers", "Documents", "Page numbers", "Show Page 1 of 3 in the footer.", true),
            SettingField.text("doc.brandName", "Documents", "Name on documents", "Shown at the top of documents. Empty uses the company name.", "", 40),
            SettingField.text("doc.footerText", "Documents", "Footer text", "A line at the bottom of every page.", "", 120),
            SettingField.choice("doc.defaultFormat", "Documents", "Preferred download", "The file type offered first on a document.", "pdf", FORMATS),
            SettingField.text("doc.designNotes", "Documents", "Design notes for the assistant", "Describe your taste in your own words, for example calm colours, large headings, no zebra stripes. The assistant follows it when it designs a document.", "", 400),
            // email
            SettingField.choice("mail.template", "Email", "Email style", "The look of emails the assistant sends for you. Empty follows your document style.", "", TEMPLATES),
            SettingField.text("mail.signature", "Email", "Sign off", "Added at the end of emails you send through the assistant.", "", 300),
            SettingField.bool("mail.copyMe", "Email", "Send me a copy", "Copy your own address on every email you send.", false),
            // assistant
            SettingField.choice("ai.tone", "Assistant", "Tone", "How the assistant talks to you.", "balanced", List.of("balanced", "concise", "friendly", "detailed")),
            SettingField.text("ai.language", "Assistant", "Reply language", "Leave empty to reply in the language you write in.", "", 30),
            SettingField.text("ai.about", "Assistant", "About me", "Anything the assistant should keep in mind, for example your work hours or how you like numbers shown.", "", 400),
            // app
            SettingField.bool("app.showSteps", "App", "Show what the assistant did", "Small chips under replies that list the tools it used.", true),
            SettingField.bool("app.compact", "App", "Compact chat", "Tighter spacing so more fits on the screen.", false),
            SettingField.bool("app.enterToSend", "App", "Enter sends the message", "On computers, press Enter to send and Shift+Enter for a new line.", true));

    public static final List<SettingField> ADMIN = List.of(
            // general
            SettingField.bool("general.enabled", "General", "Assistant switched on", "Turn the assistant off for everyone. The AI_ENABLED variable, when false, always wins over this.", true),
            SettingField.text("general.maintenanceMessage", "General", "Message while switched off", "People see this when the assistant is off.", "", 200),
            SettingField.text("general.assistantName", "General", "Assistant name", "Shown in the app header and on documents.", "Garbigo AI", 30),
            SettingField.text("general.greeting", "General", "Welcome line", "An extra line shown under the welcome heading.", "", 200),
            // model
            SettingField.baseline("model.maxTokens", "Model", "Longest answer (tokens)", "Documents need room. 3000 or more is recommended. Starts from AI_MAX_TOKENS.", 400, 8000),
            SettingField.baseline("model.maxToolRounds", "Model", "Steps per message", "How many tool steps the assistant may take for one message.", 1, 12),
            SettingField.baseline("model.historyMessages", "Model", "Chat memory (messages)", "How much of the chat the assistant reads each time.", 6, 80),
            SettingField.baseline("model.maxMessageChars", "Model", "Longest message", "Longest message a person may send, in characters.", 200, 8000),
            SettingField.choice("model.answerStyle", "Model", "Answer style", "The default length of the assistant's replies.", "balanced", List.of("concise", "balanced", "detailed")),
            SettingField.text("model.promptAddendum", "Model", "House rules", "Extra instructions added to every chat, for example how to address customers. They can never override safety rules.", "", 1500),
            SettingField.choice("model.provider", "Model", "AI provider", "Who answers. Auto follows AI_PROVIDER. The keys are kept in the environment, never here. The Model provider tab shows which are ready.", "auto", PROVIDERS),
            SettingField.choice("model.fallbackProvider", "Model", "Fallback provider", "Used when the main one is busy, down or refuses its key, so people still get an answer. None switches the fallback off.", "none", FALLBACKS),
            SettingField.text("model.anthropicModel", "Model", "Claude model", "Empty uses the default. claude-haiku-4-5 is the quickest.", "", 80),
            SettingField.text("model.openaiModel", "Model", "OpenAI model", "Empty uses the default. Pick a name from the live list on the Model provider tab.", "", 80),
            SettingField.text("model.deepseekModel", "Model", "DeepSeek model", "Empty uses the default.", "", 80),
            SettingField.text("model.grokModel", "Model", "Grok model", "Empty uses the default.", "", 80),
            SettingField.text("model.customModel", "Model", "Custom endpoint model", "The model name the custom endpoint expects.", "", 80),
            // speed
            SettingField.bool("speed.streaming", "Speed", "Show answers as they are written", "Words appear as the model writes them, so the first words come in a second or two instead of after the whole answer.", true),
            SettingField.bool("speed.parallelTools", "Speed", "Look things up side by side", "When the assistant needs several lookups for one question it runs them at the same time.", true),
            SettingField.integer("speed.oldResultChars", "Speed", "Shorten old lookup results to (characters)", "Results of earlier questions are trimmed when the chat is sent to the model. Smaller means faster and cheaper. The newest question is always sent in full.", 1500, 200, 12000),
            // access
            SettingField.list("access.disabledRoles", "Access", "Roles without the assistant", "People in these roles cannot use the assistant at all.", List.of(), ROLES),
            SettingField.tools("access.disabledTools", "Access", "Tools switched off", "The assistant will not use these tools for anyone."),
            SettingField.bool("access.moneyTools", "Access", "Money tools", "Off removes every tool that moves money. Starts from AI_MONEY_TOOLS_ENABLED.", true),
            SettingField.list("access.documentRoles", "Access", "Roles that may create documents", "Others can still chat but cannot make files.", ROLES, ROLES),
            // limits
            SettingField.baseline("limits.messagesPerMinute", "Limits", "Messages per minute", "Per person.", 1, 60),
            SettingField.baseline("limits.messagesPerDay", "Limits", "Messages per day", "Per person.", 10, 5000),
            SettingField.baseline("limits.actionsPerHour", "Limits", "Confirmed changes per hour", "Per person.", 1, 200),
            SettingField.integer("limits.documentsPerDay", "Limits", "Documents per day", "Per person.", 40, 1, 500),
            // documents
            SettingField.bool("documents.enabled", "Documents", "Documents switched on", "Off stops the assistant from creating files.", true),
            SettingField.list("documents.formats", "Documents", "Formats people may download", "Untick a format to stop offering it.", FORMATS, FORMATS),
            SettingField.integer("documents.maxRows", "Documents", "Most rows in a table", "Larger tables are cut with a note.", 2000, 50, 5000),
            SettingField.integer("documents.retentionDays", "Documents", "Keep documents for (days)", "After this a document is deleted and its link stops working.", 30, 1, 365),
            SettingField.integer("documents.maxPerUser", "Documents", "Documents kept per person", "The oldest are removed first.", 100, 5, 1000),
            SettingField.choice("documents.defaultTheme", "Documents", "Default style", "Used when a person has not chosen one.", "garbigo", THEMES),
            SettingField.list("documents.allowedThemes", "Documents", "Styles people may choose", "Leave empty to allow every style.", List.of(), THEMES),
            SettingField.bool("documents.allowCustomDesign", "Documents", "Let people change colours and fonts", "Off keeps every document to the styles above.", true),
            SettingField.text("documents.brandName", "Documents", "Company name on documents", "Shown at the top of every document.", "Garbigo", 40),
            SettingField.text("documents.footerText", "Documents", "Footer on documents", "A line at the bottom of every page.", "", 120),
            // email
            SettingField.bool("email.enabled", "Email", "Email switched on", "Off stops the assistant from sending email. It also needs the MAIL settings on this service.", true),
            SettingField.list("email.roles", "Email", "Roles that may send email", "Only these roles get the send email tool.", ROLES, ROLES),
            SettingField.list("email.externalRoles", "Email", "Roles that may email other people", "Everyone else can only send to their own address.", List.of("ADMIN", "FINANCE", "OPERATIONS", "SUPPORT"), ROLES),
            SettingField.integer("email.maxRecipients", "Email", "Most recipients per email", "", 5, 1, 50),
            SettingField.integer("email.dailyLimit", "Email", "Emails per person per day", "", 25, 1, 500),
            SettingField.list("email.allowedDomains", "Email", "Only these domains", "Leave empty to allow any domain. Example: garbigo.com", List.of(), List.of()),
            SettingField.list("email.blockedDomains", "Email", "Never these domains", "Example: mailinator.com", List.of(), List.of()),
            SettingField.integer("email.maxAttachmentMb", "Email", "Largest attachment (MB)", "Total of all files on one email.", 10, 1, 25),
            SettingField.text("email.fromName", "Email", "Sender name", "The name people see on the email.", "Garbigo", 40),
            SettingField.bool("email.showLogo", "Email", "Show the Garbigo logo", "Puts the logo at the top of every email. It travels inside the email, so it shows without loading images.", true),
            SettingField.text("email.supportEmail", "Email", "Support address", "Shown in the email footer so people can ask for help.", "", 120),
            SettingField.text("email.subjectPrefix", "Email", "Subject prefix", "For example [Garbigo]. Added before every subject.", "", 30),
            SettingField.text("email.footerNote", "Email", "Footer note", "Added to the footer of every email.", "", 200),
            SettingField.choice("email.defaultTemplate", "Email", "Default email style", "Used when the assistant does not pick one.", "letter", TEMPLATES),
            SettingField.bool("email.replyToSender", "Email", "Replies go to the person", "Reply-To is set to the person who asked the assistant to send it.", true));

    private SettingsSchema() {
    }

    public static List<Map<String, Object>> describe(List<SettingField> fields) {
        return fields.stream().map(SettingField::describe).toList();
    }

    public static Map<String, SettingField> index(List<SettingField> fields) {
        Map<String, SettingField> m = new LinkedHashMap<>();
        for (SettingField f : fields) {
            m.put(f.key(), f);
        }
        return m;
    }

    /**
     * Checks changes against the fields and returns the cleaned values. A null value means "go back to the default".
     * Anything unknown or out of range is refused with a sentence that says what to fix.
     */
    public static Map<String, Object> sanitize(List<SettingField> fields, Map<String, Object> changes) {
        Map<String, SettingField> index = index(fields);
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : changes.entrySet()) {
            SettingField f = index.get(e.getKey());
            if (f == null) {
                throw ApiException.badRequest("There is no setting called \"" + e.getKey() + "\".");
            }
            out.put(f.key(), e.getValue() == null ? null : one(f, e.getValue()));
        }
        return out;
    }

    private static Object one(SettingField f, Object v) {
        switch (f.type()) {
            case "bool" -> {
                if (v instanceof Boolean) {
                    return v;
                }
                throw ApiException.badRequest(f.label() + " must be on or off.");
            }
            case "int" -> {
                if (!(v instanceof Number n) || n.doubleValue() != Math.rint(n.doubleValue())) {
                    throw ApiException.badRequest(f.label() + " must be a whole number.");
                }
                long x = n.longValue();
                if (x < f.min() || x > f.max()) {
                    throw ApiException.badRequest(f.label() + " must be between " + f.min() + " and " + f.max() + ".");
                }
                return (int) x;
            }
            case "text", "longtext" -> {
                if (!(v instanceof String s)) {
                    throw ApiException.badRequest(f.label() + " must be text.");
                }
                String t = clean(s);
                if (t.length() > f.max()) {
                    throw ApiException.badRequest(f.label() + " can be at most " + f.max() + " characters.");
                }
                if (f.key().equals("email.supportEmail") && !t.isEmpty() && !t.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
                    throw ApiException.badRequest("That does not look like an email address.");
                }
                return t;
            }
            case "enum" -> {
                if (!(v instanceof String s) || !f.options().contains(s.strip())) {
                    throw ApiException.badRequest(f.label() + " must be one of: " + String.join(", ", f.options().stream().map(o -> o.isEmpty() ? "(default)" : o).toList()) + ".");
                }
                return s.strip();
            }
            case "color" -> {
                if (!(v instanceof String s)) {
                    throw ApiException.badRequest(f.label() + " must be a colour such as #0E5A3A.");
                }
                if (s.isBlank()) {
                    return "";
                }
                int rgb = Design.parseColor(s);
                if (rgb < 0) {
                    throw ApiException.badRequest(f.label() + " must be a colour such as #0E5A3A.");
                }
                return Design.hex(rgb);
            }
            case "list", "tools" -> {
                if (!(v instanceof List<?> list)) {
                    throw ApiException.badRequest(f.label() + " must be a list.");
                }
                if (list.size() > 200) {
                    throw ApiException.badRequest(f.label() + " has too many items.");
                }
                Set<String> seen = new LinkedHashSet<>();
                boolean domains = f.key().endsWith("Domains");
                for (Object o : list) {
                    if (!(o instanceof String s)) {
                        throw ApiException.badRequest(f.label() + " must be a list of text items.");
                    }
                    String item = clean(s);
                    if (domains) {
                        item = item.toLowerCase(Locale.ROOT).replaceFirst("^@", "");
                        if (!item.matches("[a-z0-9.-]+\\.[a-z]{2,}")) {
                            throw ApiException.badRequest("\"" + s + "\" is not a domain such as garbigo.com.");
                        }
                    } else if (!f.options().isEmpty() && !f.options().contains(item)) {
                        throw ApiException.badRequest("\"" + s + "\" is not a choice for " + f.label() + ".");
                    } else if (f.type().equals("tools") && !item.matches("[a-z0-9_]{2,60}")) {
                        throw ApiException.badRequest("\"" + s + "\" is not a tool name.");
                    }
                    if (!item.isEmpty() && item.length() <= 80) {
                        seen.add(item);
                    }
                }
                return new ArrayList<>(seen);
            }
            default -> throw ApiException.badRequest("Unsupported setting.");
        }
    }

    /** Empty (keep the style's own) followed by every typeface. */
    private static List<String> fonts() {
        List<String> out = new ArrayList<>();
        out.add("");
        out.addAll(Typefaces.ids());
        return List.copyOf(out);
    }

    private static String clean(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (char c : s.toCharArray()) {
            if (c >= 32 || c == '\n') {
                sb.append(c);
            }
        }
        return sb.toString().strip();
    }
}
