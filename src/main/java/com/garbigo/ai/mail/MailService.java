package com.garbigo.ai.mail;

import com.garbigo.ai.config.AiProperties;
import com.garbigo.ai.doc.Design;
import com.garbigo.ai.doc.DocFormat;
import com.garbigo.ai.doc.DocumentRenderer;
import com.garbigo.ai.doc.Designs;
import com.garbigo.ai.document.DocumentService;
import com.garbigo.ai.exception.DocumentException;
import com.garbigo.ai.exception.EmailException;
import com.garbigo.ai.security.AuthenticatedUser;
import com.garbigo.ai.settings.SettingsService;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.data.domain.PageRequest;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Sends email for the assistant, through the same mail account auth-service uses (MAIL_HOST, MAIL_PORT, MAIL_USERNAME,
 * MAIL_PASSWORD). Every email passes the administrator's rules before it leaves: who may send, who they may send to,
 * how many, how big. Every email says it was sent with the assistant, and every attempt is logged.
 */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);
    private static final Pattern ADDRESS = Pattern.compile("^[A-Za-z0-9._%+'\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$");
    private static final int MAX_FILES = 6;

    /** The mail account in use, with the user name partly hidden. Never the password. */
    public record Status(boolean configured, boolean enabled, boolean ready, String host, int port, String username,
                         String from, String problem) {
    }

    public record SendResult(boolean sent, List<String> to, List<String> attachments, String message) {
    }

    private final AiProperties props;
    private final FallbackMailSender sender;
    private final SettingsService settings;
    private final DocumentService documents;
    private final EmailLogRepository logs;

    /** Where the pictures are hosted (EMAIL_ASSETS_BASE_URL). Empty means the logo is embedded in each email. */
    @Value("${EMAIL_ASSETS_BASE_URL:}")
    private String assetsBase = "";

    public MailService(AiProperties props, FallbackMailSender sender, SettingsService settings, DocumentService documents,
                       EmailLogRepository logs) {
        this.props = props;
        this.sender = sender;
        this.settings = settings;
        this.documents = documents;
        this.logs = logs;
    }

    // status

    public Status status() {
        AiProperties.Mail m = props.mail();
        boolean configured = m.configured();
        boolean enabled = settings.bool("email.enabled");
        String problem = null;
        if (!configured) {
            problem = "Add MAIL_USERNAME and MAIL_PASSWORD (the same values auth-service uses) to the AI service and restart it.";
        } else if (fromAddress().isEmpty()) {
            problem = "MAIL_USERNAME is not an email address, so set MAIL_FROM to the address emails should come from.";
        } else if (!enabled) {
            problem = "Email is switched off in the AI settings.";
        }
        return new Status(configured, enabled, configured && enabled && problem == null, m.host(), m.port(),
                mask(MailCredentials.cleanUsername(m.username())), fromAddress(), problem);
    }

    /** Whether the send email tool should exist for this role at all. */
    public boolean available(String role) {
        return settings.bool("email.enabled") && props.mail().configured() && settings.list("email.roles").contains(role);
    }

    // sending

    /**
     * Everything that can be checked without sending: switches, role, recipients, limits and that the documents exist.
     * Used before the confirmation card is shown, so a mistake is caught while the assistant can still fix it.
     */
    public void precheck(AuthenticatedUser user, EmailRequest req) {
        List<String> to = gate(user, req);
        if (req.documentIds() != null) {
            for (String id : req.documentIds()) {
                if (documents.find(id.strip(), user.id()).isEmpty()) {
                    throw new EmailException("There is no document with the id " + id + " for this person. Use list_documents to find the right id.", 400);
                }
            }
        }
        if (req.formats() != null) {
            for (String f : req.formats()) {
                if (DocFormat.of(f).isEmpty()) {
                    throw new EmailException("\"" + f + "\" is not a file type I can attach. Use pdf, docx, xlsx, csv, html, md, txt, json, svg, png or jpg.", 400);
                }
            }
        }
        if (to.isEmpty()) {
            throw new EmailException("Who should it go to?", 400);
        }
    }

    private List<String> gate(AuthenticatedUser user, EmailRequest req) {
        if (!settings.bool("email.enabled")) {
            throw new EmailException("Sending email is switched off right now.", 503);
        }
        if (!props.mail().configured() || fromAddress().isEmpty()) {
            throw new EmailException("Email is not set up on this service yet. An administrator needs to add the mail account.", 503);
        }
        if (!settings.list("email.roles").contains(user.role())) {
            throw new EmailException("Your role cannot send email through the assistant.", 403);
        }
        List<String> to = recipients(user, req.to());
        checkRecipients(user, to);
        Instant dayAgo = Instant.now().minus(24, ChronoUnit.HOURS);
        if (logs.countByUserIdAndStatusAndAtAfter(user.id(), "SENT", dayAgo) >= settings.integer("email.dailyLimit")) {
            throw new EmailException("You have reached the daily limit for emails. It frees up again within 24 hours.", 429);
        }
        subject(req.subject());
        String text = req.body() == null ? "" : req.body().strip();
        if (text.isEmpty()) {
            throw new EmailException("The email needs a message.", 400);
        }
        if (text.length() > 8000) {
            throw new EmailException("The message is too long. Keep it under 8000 characters.", 400);
        }
        return to;
    }

    public SendResult send(AuthenticatedUser user, EmailRequest req) {
        List<String> to = gate(user, req);
        String subject = subject(req.subject());
        String body = req.body().strip();

        Map<String, Object> userValues = settings.userValues(user.id());
        List<Attachment> files = attachments(user, req, userValues);
        Design design = design(userValues);
        String template = firstOf(req.template(), String.valueOf(userValues.get("mail.template")), settings.text("email.defaultTemplate"), "letter");
        if (!EmailTemplates.TEMPLATES.contains(template)) {
            template = "letter";
        }
        String brand = firstOf(String.valueOf(userValues.get("doc.brandName")), settings.text("documents.brandName"), "Garbigo");
        List<EmailTemplates.Attached> shown = new ArrayList<>();
        for (Attachment a : files) {
            shown.add(new EmailTemplates.Attached(a.name(), a.kind(), a.bytes().length));
        }
        EmailTemplates.Built built = EmailTemplates.build(new EmailTemplates.Content(template, subject, clean(req.heading(), 120), body,
                details(req.details()), clean(req.tone(), 10), user.name() == null || user.name().isBlank() ? "a Garbigo user" : user.name(),
                user.email(), brand, settings.text("email.supportEmail"), settings.text("email.footerNote"),
                String.valueOf(userValues.getOrDefault("mail.signature", "")).strip(), shown, showLogo()), design);

        String fullSubject = settings.text("email.subjectPrefix").isBlank() ? subject : settings.text("email.subjectPrefix").strip() + " " + subject;
        List<String> cc = new ArrayList<>();
        if ((req.copyMe() || Boolean.TRUE.equals(userValues.get("mail.copyMe"))) && ok(user.email()) && !to.contains(lower(user.email()))) {
            cc.add(user.email().strip());
        }
        deliver(user, to, cc, fullSubject, built, files, template);
        return new SendResult(true, to, files.stream().map(Attachment::name).toList(),
                "Sent to " + String.join(", ", to) + (files.isEmpty() ? "." : " with " + files.size() + (files.size() == 1 ? " file." : " files.")));
    }

    /** Lets an administrator check the mail account from the AI settings. */
    public SendResult sendTest(AuthenticatedUser admin, String to) {
        String address = to == null || to.isBlank() ? admin.email() : to.strip();
        if (!ok(address)) {
            throw new EmailException("Give an email address to send the test to.", 400);
        }
        if (!props.mail().configured() || fromAddress().isEmpty()) {
            throw new EmailException("Email is not set up on this service yet. " + status().problem(), 503);
        }
        Design design = Designs.resolve(settings.text("documents.defaultTheme"), Map.of(), settings.text("documents.brandName"), "");
        String name = admin.name() == null || admin.name().isBlank() ? "an administrator" : admin.name();
        EmailTemplates.Built built = EmailTemplates.build(new EmailTemplates.Content("notice", "Garbigo AI test email", "Email is working",
                "This is a test message from the Garbigo AI service.\n\nIf you can read it, the mail account is set up correctly and the assistant can send email.",
                List.of("Mail server: " + props.mail().host() + ":" + props.mail().port(), "Sent from: " + fromAddress()), "success", name,
                admin.email(), settings.text("documents.brandName"), settings.text("email.supportEmail"), "", "", List.of(), showLogo()), design);
        String prefix = settings.text("email.subjectPrefix").isBlank() ? "" : settings.text("email.subjectPrefix").strip() + " ";
        deliver(admin, List.of(lower(address)), List.of(), prefix + "Garbigo AI test email", built, List.of(), "test");
        return new SendResult(true, List.of(lower(address)), List.of(), "Test email sent to " + address + ".");
    }

    public List<EmailLog> recent(String userId, int limit) {
        PageRequest page = PageRequest.of(0, Math.max(1, Math.min(limit, 500)));
        return userId == null || userId.isBlank() ? logs.findByOrderByAtDesc(page) : logs.findByUserIdOrderByAtDesc(userId, page);
    }

    // internals

    /** Whether the Garbigo logo goes on the email: the administrators' switch, and the picture must be in the build. */
    private boolean showLogo() {
        return settings.bool("email.showLogo") && BrandLogo.png() != null;
    }

    private record Attachment(String name, String kind, String mime, byte[] bytes) {
    }

    private void deliver(AuthenticatedUser user, List<String> to, List<String> cc, String subject, EmailTemplates.Built built,
                         List<Attachment> files, String template) {
        String status = "SENT";
        String error = null;
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(new InternetAddress(fromAddress(), clean(settings.text("email.fromName"), 40).isBlank() ? "Garbigo" : clean(settings.text("email.fromName"), 40), "UTF-8"));
            helper.setTo(to.toArray(new String[0]));
            if (!cc.isEmpty()) {
                helper.setCc(cc.toArray(new String[0]));
            }
            if (settings.bool("email.replyToSender") && ok(user.email())) {
                helper.setReplyTo(user.email().strip());
            }
            helper.setSubject(subject);
            String hosted = InlineImage.hostedBase(assetsBase);
            String html = hosted.isEmpty() ? built.html() : built.html().replace("cid:" + BrandLogo.CID, hosted + "/" + BrandLogo.CID + ".png");
            helper.setText(built.text(), html);
            for (Attachment a : files) {
                helper.addAttachment(a.name(), new ByteArrayResource(a.bytes()), a.mime());
            }
            byte[] logo = BrandLogo.png();
            if (hosted.isEmpty() && logo != null && built.html().contains("cid:" + BrandLogo.CID)) {
                InlineImage.add(helper, BrandLogo.CID, logo, "image/png");
            }
            message.addHeader("X-Garbigo-AI", "sent-on-behalf-of-user");
            sender.send(message);
        } catch (MailAuthenticationException e) {
            status = "FAILED";
            error = "The mail server refused the sign in";
            record(user, to, subject, template, files, status, error);
            log.warn("MAIL: the mail server refused the sign in. Check MAIL_USERNAME and MAIL_PASSWORD.");
            throw new EmailException("The mail server refused the sign in. An administrator needs to check MAIL_USERNAME and MAIL_PASSWORD on the AI service.", 502);
        } catch (MailSendException e) {
            status = "FAILED";
            error = "The mail server did not accept the email";
            record(user, to, subject, template, files, status, error);
            log.warn("MAIL: send failed: {}", rootMessage(e));
            throw new EmailException("The mail server did not accept the email. Check the address and try again.", 502);
        } catch (MailException | jakarta.mail.MessagingException | java.io.UnsupportedEncodingException e) {
            status = "FAILED";
            error = "Could not send";
            record(user, to, subject, template, files, status, error);
            log.warn("MAIL: send failed: {}", e.getClass().getSimpleName());
            throw new EmailException("The email could not be sent right now. Please try again shortly.", 502);
        }
        record(user, to, subject, template, files, status, error);
    }

    private void record(AuthenticatedUser user, List<String> to, String subject, String template, List<Attachment> files,
                        String status, String error) {
        try {
            logs.save(new EmailLog(null, user.id(), user.email(), user.role(), String.join(", ", to), subject, template,
                    String.join(", ", files.stream().map(Attachment::name).toList()), status, error, Instant.now()));
        } catch (RuntimeException e) {
            log.warn("MAIL: could not write the email log: {}", e.getClass().getSimpleName());
        }
    }

    private List<String> recipients(AuthenticatedUser user, List<String> raw) {
        Set<String> out = new LinkedHashSet<>();
        if (raw != null) {
            for (String r : raw) {
                if (r == null) {
                    continue;
                }
                for (String part : r.split("[,;]")) {
                    String a = part.strip();
                    if (a.isEmpty()) {
                        continue;
                    }
                    if (a.equalsIgnoreCase("me") || a.equalsIgnoreCase("myself")) {
                        if (!ok(user.email())) {
                            throw new EmailException("I do not have an email address for you. Ask for the address to send to.", 400);
                        }
                        a = user.email().strip();
                    }
                    if (!ok(a)) {
                        throw new EmailException("\"" + a + "\" is not a valid email address.", 400);
                    }
                    out.add(lower(a));
                }
            }
        }
        if (out.isEmpty()) {
            throw new EmailException("Who should it go to? Give at least one email address, or \"me\".", 400);
        }
        return new ArrayList<>(out);
    }

    private void checkRecipients(AuthenticatedUser user, List<String> to) {
        if (to.size() > settings.integer("email.maxRecipients")) {
            throw new EmailException("An email can go to at most " + settings.integer("email.maxRecipients") + " people at once.", 400);
        }
        boolean external = settings.list("email.externalRoles").contains(user.role());
        List<String> allow = settings.list("email.allowedDomains");
        List<String> block = settings.list("email.blockedDomains");
        String own = lower(user.email());
        for (String address : to) {
            boolean self = address.equals(own);
            if (!external && !self) {
                throw new EmailException("Your role can send email only to your own address (" + (own.isEmpty() ? "none on file" : own)
                        + "). Send it to yourself and forward it from there.", 403);
            }
            String domain = address.substring(address.indexOf('@') + 1);
            if (block.contains(domain)) {
                throw new EmailException("Emails to " + domain + " are not allowed.", 403);
            }
            if (!self && !allow.isEmpty() && !allow.contains(domain)) {
                throw new EmailException("Emails can only go to these domains: " + String.join(", ", allow) + ".", 403);
            }
        }
    }

    private List<Attachment> attachments(AuthenticatedUser user, EmailRequest req, Map<String, Object> userValues) {
        List<Attachment> out = new ArrayList<>();
        if (req.documentIds() == null || req.documentIds().isEmpty()) {
            return out;
        }
        List<String> formats = new ArrayList<>();
        if (req.formats() != null) {
            for (String f : req.formats()) {
                if (f != null && !f.isBlank()) {
                    formats.add(f.strip());
                }
            }
        }
        if (formats.isEmpty()) {
            formats.add(String.valueOf(userValues.getOrDefault("doc.defaultFormat", "pdf")));
        }
        long total = 0;
        long limit = settings.integer("email.maxAttachmentMb") * 1024L * 1024L;
        for (String id : req.documentIds()) {
            for (String format : formats) {
                if (out.size() >= MAX_FILES) {
                    throw new EmailException("An email can carry at most " + MAX_FILES + " files.", 400);
                }
                DocumentRenderer.Rendered r;
                try {
                    r = documents.render(id.strip(), user.id(), format, null);
                } catch (DocumentException e) {
                    throw new EmailException("Could not attach " + id + " as " + format + ": " + e.getMessage(), e.status());
                }
                total += r.bytes().length;
                if (total > limit) {
                    throw new EmailException("The files are larger than the " + settings.integer("email.maxAttachmentMb")
                            + " MB an email may carry. Attach fewer files, or choose a smaller format such as PDF.", 413);
                }
                out.add(new Attachment(r.fileName(), r.format().ext(), r.mime().split(";")[0], r.bytes()));
            }
        }
        return out;
    }

    private Design design(Map<String, Object> userValues) {
        Map<String, Object> changes = new LinkedHashMap<>();
        Object accent = userValues.get("doc.accent");
        if (settings.bool("documents.allowCustomDesign") && accent instanceof String s && !s.isBlank()) {
            changes.put("accent", s);
        }
        String theme = String.valueOf(userValues.getOrDefault("doc.theme", "garbigo"));
        return Designs.resolve(theme, changes, "Garbigo", "");
    }

    private String fromAddress() {
        String from = props.mail().from() == null ? "" : props.mail().from().strip();
        if (!from.isEmpty()) {
            return ok(from) ? from : "";
        }
        String user = MailCredentials.cleanUsername(props.mail().username());
        return ok(user) ? user : "";
    }

    private static List<String> details(List<String> raw) {
        List<String> out = new ArrayList<>();
        if (raw != null) {
            for (String d : raw) {
                String c = clean(d, 200);
                if (!c.isEmpty() && out.size() < 12) {
                    out.add(c);
                }
            }
        }
        return out;
    }

    private static String subject(String raw) {
        String s = clean(raw, 150);
        if (s.isEmpty()) {
            throw new EmailException("The email needs a subject.", 400);
        }
        return s;
    }

    /** Single line, no control characters, so nothing can inject a header. */
    private static String clean(String s, int max) {
        if (s == null) {
            return "";
        }
        String t = s.replaceAll("[\\r\\n\\t]+", " ").replaceAll("\\p{Cntrl}", "").strip();
        return t.length() > max ? t.substring(0, max) : t;
    }

    private static boolean ok(String address) {
        return address != null && address.length() <= 254 && ADDRESS.matcher(address.strip()).matches();
    }

    private static String lower(String s) {
        return s == null ? "" : s.strip().toLowerCase(Locale.ROOT);
    }

    private static String firstOf(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank() && !v.equals("null")) {
                return v.strip();
            }
        }
        return "";
    }

    private static String mask(String user) {
        int at = user.indexOf('@');
        if (user.isEmpty()) {
            return "";
        }
        if (at < 0) {
            return user.length() <= 2 ? "**" : user.substring(0, 2) + "***";
        }
        String local = user.substring(0, at);
        return (local.length() <= 2 ? local.substring(0, 1) : local.substring(0, 2)) + "***" + user.substring(at);
    }

    private static String rootMessage(Throwable e) {
        Throwable t = e;
        while (t.getCause() != null && t.getCause() != t) {
            t = t.getCause();
        }
        String m = t.getMessage();
        return t.getClass().getSimpleName() + (m == null ? "" : ": " + (m.length() > 120 ? m.substring(0, 120) : m));
    }
}
