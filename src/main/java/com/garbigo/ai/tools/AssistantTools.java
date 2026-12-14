package com.garbigo.ai.tools;

import static com.garbigo.ai.tools.ToolBuilder.tool;

import com.garbigo.ai.constant.Roles;
import com.garbigo.ai.doc.Designs;
import com.garbigo.ai.doc.Typefaces;
import com.garbigo.ai.enums.Risk;

import java.util.ArrayList;
import java.util.List;

/**
 * The tools the assistant has of its own, besides the ones that call other Garbigo services: making and restyling
 * documents, sending email, and reading and changing the person's own assistant settings.
 */
public final class AssistantTools {

    public static final String CREATE_DOCUMENT = "create_document";
    public static final String RESTYLE_DOCUMENT = "restyle_document";
    public static final String LIST_DOCUMENTS = "list_documents";
    public static final String SEND_EMAIL = "send_email";
    public static final String GET_SETTINGS = "get_my_ai_settings";
    public static final String UPDATE_SETTINGS = "update_my_ai_settings";

    private static final String BLOCKS = """
            The content, as a list of blocks in reading order. Each block is an object with a "type":
            heading {text, level 1-3};
            paragraph {text}, where **double stars** make bold;
            bullets {items:[text], ordered:false};
            table {title, columns:[name or {key,label,align,format}], rows:[[cell,...]] or [{key:value}], sum_columns:[column], source:{tool,path,limit}}. \
            format is money, int, percent, date or datetime. sum_columns adds a Total row;
            metrics {items:[{label,value,note}]} for 2 to 5 headline numbers;
            chart {kind:bar|line|pie|donut, title, labels:[text], series:[{name,values:[number]}], unit};
            callout {tone:info|success|warning|danger, title, text};
            quote {text, by};
            pairs {title, items:[{label,value}]} for key facts such as a statement header;
            divider {}; page_break {}.
            For a table of many rows, do not write the rows yourself. Call the read tool that lists them first, then give the table \
            "source":{"tool":"<that tool>","path":"<where the list is in its answer, empty if the answer is the list>","limit":500} and \
            columns as [{key,label}] where key is the field name in each item. Structure a report as: a short title, metrics for the \
            headline numbers, a heading and a paragraph for each finding, tables for the detail, charts where a picture helps, and a \
            callout for what needs attention.""";

    private AssistantTools() {
    }

    public static List<ToolSpec> all() {
        List<ToolSpec> out = new ArrayList<>();

        out.add(tool(CREATE_DOCUMENT)
                .about("Make a professional document the person can download from the chat as PDF, Word, Excel, CSV, a web page, "
                        + "Markdown, text, JSON, SVG, PNG or JPG. Use it whenever the person asks for a report, summary, statement, "
                        + "schedule, list, letter, certificate, checklist, export or any file. The app shows it as a card with a preview and "
                        + "download buttons, so after calling it say what you made in one or two sentences and do not paste its content. "
                        + "Always take figures from tool results or from the person, never invent them. Choose a theme that fits, or the "
                        + "person's own saved style is used. " + "Themes: " + themeList(true) + ". "
                        + "To follow a look the person describes, set design fields: accent (a #RRGGBB colour), font (" + Typefaces.forModel() + "; PDF and pictures draw the nearest of sans, serif or mono), "
                        + "layout (band, plain, centered), tableLook (filled, ruled, grid), zebra (true or false), orientation (portrait or "
                        + "landscape), cover (true for a cover page), pageNumbers, footer, brand.")
                .roles(Roles.ALL).risk(Risk.SAFE_WRITE)
                .args(Schema.obj()
                        .str("title", "The document title", true)
                        .str("subtitle", "A line under the title, such as the period covered", false)
                        .str("fileName", "A short file name without the extension", false)
                        .str("theme", "A theme id. Leave out to use the person's saved style", false)
                        .freeObject("design", "Design changes on top of the theme, see the tool description", false)
                        .freeList("blocks", BLOCKS, true, 300))
                .build());

        out.add(tool(RESTYLE_DOCUMENT)
                .about("Give a document you already made a new look, without rewriting it. Use it when the person says things like "
                        + "make it darker, use a serif font, change the colour to blue, add a cover page or use a different style. "
                        + "Get the document_id from the card or from list_documents. Themes: " + themeList(false) + ".")
                .roles(Roles.ALL).risk(Risk.SAFE_WRITE)
                .args(Schema.obj()
                        .str("document_id", "The id of the document", true)
                        .str("theme", "A theme id. Leave out to keep the theme and change only the design fields", false)
                        .freeObject("design", "accent, font, layout, tableLook, zebra, orientation, cover, pageNumbers, footer, brand. "
                                + "Use an empty string to put a field back to the theme's own value", false))
                .build());

        out.add(tool(LIST_DOCUMENTS)
                .about("The person's recent documents, newest first, with their ids. Use it to find a document to restyle or send.")
                .roles(Roles.ALL).risk(Risk.READ)
                .args(Schema.obj().integer("limit", "How many to list, up to 30", false, 1, 30))
                .build());

        out.add(tool(SEND_EMAIL)
                .about("Send an email for the person, with documents attached if they want. It does not send at once: the person sees a "
                        + "card with the exact recipients, subject and message and must press Confirm. Write the whole message yourself "
                        + "in the person's voice, polite and clear, in plain text (blank line between paragraphs, lines starting with - "
                        + "for a list, **bold** for emphasis). Use \"me\" as the recipient to send to the person themselves. Never invent "
                        + "an address: use only addresses the person gave or a tool returned. Attach a document by its id after "
                        + "create_document. Templates: letter (personal), document (a file is the point), report (summary with key facts), "
                        + "notice (short alert; set tone).")
                .roles(Roles.ALL).risk(Risk.WRITE)
                .args(Schema.obj()
                        .strings("to", "Recipient email addresses, or \"me\"", true)
                        .str("subject", "The subject line", true)
                        .str("body", "The message, in plain text", true)
                        .str("heading", "An optional headline shown at the top of the email", false)
                        .str("template", "Email layout", false, "letter", "document", "report", "notice")
                        .str("tone", "For the notice layout", false, "info", "success", "warning", "danger")
                        .strings("details", "Key facts shown in a small table, each written as Label: value", false)
                        .strings("document_ids", "Ids of documents to attach", false)
                        .strings("attach_formats", "File types for the attachments, such as pdf, docx, xlsx, csv. Default pdf", false)
                        .bool("copy_me", "Also copy the person on it", false))
                .summary(a -> "Send an email \"" + a.get("subject") + "\" to " + (a.get("to") instanceof java.util.List<?> l
                        ? l.stream().map(x -> "me".equalsIgnoreCase(String.valueOf(x)) ? "yourself" : String.valueOf(x))
                                .collect(java.util.stream.Collectors.joining(", "))
                        : String.valueOf(a.get("to"))))
                .build());

        out.add(tool(GET_SETTINGS)
                .about("The person's own assistant settings: document style, email style, tone and more. Read it when they ask what "
                        + "their settings are, or before you change one.")
                .roles(Roles.ALL).risk(Risk.READ)
                .build());

        out.add(tool(UPDATE_SETTINGS)
                .about("Change the person's own assistant settings when they ask, for example make documents green and formal, prefer "
                        + "Excel downloads, or sign off emails with their name. Only their own settings, never anyone else's. Keys: "
                        + "doc.theme, doc.accent, doc.font, doc.layout, doc.tableLook, doc.orientation, doc.cover, doc.pageNumbers, "
                        + "doc.brandName, doc.footerText, doc.defaultFormat, doc.designNotes, mail.template, mail.signature, mail.copyMe, "
                        + "ai.tone, ai.language, ai.about.")
                .roles(Roles.ALL).risk(Risk.SAFE_WRITE)
                .args(Schema.obj().freeObject("changes", "Setting keys with their new values. A null value puts a setting back to its default", true))
                .build());

        return out;
    }

    private static String themeList(boolean withDescriptions) {
        StringBuilder sb = new StringBuilder();
        for (Designs.Preset p : Designs.presets()) {
            if (sb.length() > 0) {
                sb.append(withDescriptions ? "; " : ", ");
            }
            sb.append(p.id());
            if (withDescriptions) {
                sb.append(" (").append(p.description()).append(")");
            }
        }
        return sb.toString();
    }
}
