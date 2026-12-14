package com.garbigo.ai.document;

import com.garbigo.ai.constant.Roles;
import com.garbigo.ai.doc.Design;
import com.garbigo.ai.doc.DocFormat;
import com.garbigo.ai.doc.DocSpec;
import com.garbigo.ai.doc.DocumentRenderer;
import com.garbigo.ai.doc.Designs;
import com.garbigo.ai.doc.SpecParser;
import com.garbigo.ai.exception.DocumentException;
import com.garbigo.ai.security.AuthenticatedUser;
import com.garbigo.ai.settings.SettingsService;
import com.garbigo.ai.util.Json;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Makes, stores and draws the documents the assistant creates. A document is stored as content plus design. Any format
 * is produced from that when it is asked for, so the same document can be a PDF, a Word file, a spreadsheet or a
 * picture, and can be restyled without writing it again.
 */
@Service
public class DocumentService {

    private static final Logger log = LoggerFactory.getLogger(DocumentService.class);
    private static final Set<String> DESIGN_KEYS = Set.of("accent", "font", "layout", "tableLook", "zebra", "orientation",
            "cover", "pageNumbers", "footer", "brand");
    private static final int MAX_SPEC_CHARS = 9_000_000;

    private final DocumentRepository repository;
    private final SettingsService settings;
    /** Drawing a big picture or a long PDF takes memory, so only a few run at once. */
    private final Semaphore slots = new Semaphore(3);
    private final Map<String, byte[]> previews = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, byte[]> eldest) {
            return size() > 48;
        }
    };

    public DocumentService(DocumentRepository repository, SettingsService settings) {
        this.repository = repository;
        this.settings = settings;
    }

    // making

    public DocInfo create(AuthenticatedUser user, String conversationId, long seq, Map<String, Object> input,
                          SpecParser.Results results, String timezone) {
        requireAllowed(user);
        Instant dayStart = Instant.now().minus(24, ChronoUnit.HOURS);
        if (repository.countByUserIdAndCreatedAtAfter(user.id(), dayStart) >= settings.integer("limits.documentsPerDay")) {
            throw new DocumentException("You have reached today's limit for new documents. It frees up again within 24 hours.", 429);
        }

        Map<String, Object> userValues = settings.userValues(user.id());
        Map<String, Object> in = new LinkedHashMap<>(input);
        in.putIfAbsent("author", user.name() == null ? "" : user.name());

        String theme = pickTheme(text(in.get("theme")), String.valueOf(userValues.get("doc.theme")));
        Map<String, Object> changes = new LinkedHashMap<>();
        if (settings.bool("documents.allowCustomDesign")) {
            changes.putAll(fromUser(userValues));
            if (in.get("design") instanceof Map<?, ?> m) {
                for (Map.Entry<?, ?> e : m.entrySet()) {
                    if (DESIGN_KEYS.contains(String.valueOf(e.getKey())) && e.getValue() != null) {
                        changes.put(String.valueOf(e.getKey()), e.getValue());
                    }
                }
            }
        }
        String brand = firstNonBlank(text(userValues.get("doc.brandName")), settings.text("documents.brandName"), "Garbigo");
        String footer = firstNonBlank(text(userValues.get("doc.footerText")), settings.text("documents.footerText"), "");

        int maxRows = Math.max(50, settings.integer("documents.maxRows"));
        SpecParser parser = new SpecParser(new SpecParser.Limits(200, maxRows, Math.min(20_000, maxRows * 4), 30), results, zone(timezone));
        DocSpec spec = parser.parse(in);
        Design design = Designs.resolve(theme, changes, brand, footer);
        int pages = DocumentRenderer.pageCount(spec, design);

        String specJson = Json.write(spec.toMap());
        if (specJson.length() > MAX_SPEC_CHARS) {
            throw new DocumentException("That document is too large to keep. Split it into smaller documents.", 413);
        }
        Instant now = Instant.now();
        int retention = Math.max(1, settings.integer("documents.retentionDays"));
        GeneratedDocument saved = repository.save(new GeneratedDocument(null, user.id(), conversationId, seq, spec.title(),
                spec.fileName(), specJson, theme, Json.write(changes), brand, footer, pages, spec.rowCount(), now, now,
                now.plus(Duration.ofDays(retention))));
        prune(user.id());
        return info(saved);
    }

    // reading

    public Optional<GeneratedDocument> find(String id, String userId) {
        return repository.findByIdAndUserId(id, userId);
    }

    public GeneratedDocument require(String id, String userId) {
        return find(id, userId).orElseThrow(() -> new DocumentException("That document was not found. It may have been deleted or expired.", 404));
    }

    public List<DocInfo> list(String userId, String conversationId, int limit) {
        List<GeneratedDocument> docs = conversationId == null || conversationId.isBlank()
                ? repository.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(0, Math.max(1, Math.min(limit, 200))))
                : repository.findByUserIdAndConversationIdOrderByCreatedAtAsc(userId, conversationId);
        return docs.stream().map(this::info).toList();
    }

    public void delete(String id, String userId) {
        find(id, userId).ifPresent(repository::delete);
    }

    public void deleteAll(String userId) {
        repository.deleteByUserId(userId);
    }

    /** The formats this document may be downloaded as: switched on by the administrator and possible on this server. */
    public List<DocInfo.Format> formats() {
        List<String> allowed = settings.list("documents.formats");
        List<DocInfo.Format> out = new ArrayList<>();
        for (DocFormat f : DocumentRenderer.available()) {
            if (allowed.isEmpty() || allowed.contains(f.ext())) {
                out.add(new DocInfo.Format(f.ext(), f.label(), f.mime()));
            }
        }
        return out;
    }

    public DocInfo info(GeneratedDocument d) {
        Design design = design(d, Map.of());
        return new DocInfo(d.id(), d.title(), d.fileName(), d.pages(), d.rows(), d.theme(), design.toMap(), formats(),
                d.messageSeq(), d.conversationId(), d.createdAt().toString(), d.expiresAt().toString());
    }

    // drawing

    /** The file in this format. A theme and design changes may be given to see another look without saving it. */
    public DocumentRenderer.Rendered render(String id, String userId, String format, Map<String, Object> look) {
        GeneratedDocument d = require(id, userId);
        DocFormat f = DocFormat.of(format).orElseThrow(() -> new DocumentException(
                "\"" + format + "\" is not a format I can make. Choose one of: " + formats().stream().map(DocInfo.Format::ext).toList() + ".", 400));
        boolean on = formats().stream().anyMatch(x -> x.ext().equals(f.ext()));
        if (!on) {
            throw new DocumentException(f.label() + " files are not available. Choose one of: "
                    + formats().stream().map(DocInfo.Format::ext).toList() + ".", 422);
        }
        return draw(d, f, look);
    }

    /** First page as a picture for the card. Null when this server cannot draw pictures. */
    public byte[] preview(String id, String userId, int width, Map<String, Object> look) {
        GeneratedDocument d = require(id, userId);
        int w = Math.max(160, Math.min(width, 900));
        String key = d.id() + "|" + d.updatedAt() + "|" + w + "|" + Json.write(look == null ? Map.of() : look);
        synchronized (previews) {
            byte[] hit = previews.get(key);
            if (hit != null) {
                return hit;
            }
        }
        acquire();
        try {
            DocSpec spec = spec(d);
            byte[] png = DocumentRenderer.preview(spec, design(d, look), w);
            if (png != null) {
                synchronized (previews) {
                    previews.put(key, png);
                }
            }
            return png;
        } finally {
            slots.release();
        }
    }

    private DocumentRenderer.Rendered draw(GeneratedDocument d, DocFormat f, Map<String, Object> look) {
        acquire();
        try {
            return DocumentRenderer.render(spec(d), design(d, look), f);
        } finally {
            slots.release();
        }
    }

    private void acquire() {
        try {
            if (!slots.tryAcquire(20, TimeUnit.SECONDS)) {
                throw new DocumentException("The server is busy making other files. Please try again in a moment.", 503);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new DocumentException("The request was interrupted. Please try again.", 503);
        }
    }

    // restyling

    /** Saves a new look for the document. Content is not touched. */
    public DocInfo restyle(String id, String userId, String themeId, Map<String, Object> design) {
        GeneratedDocument d = require(id, userId);
        String theme = themeId == null || themeId.isBlank() ? d.theme() : pickTheme(themeId, d.theme());
        Map<String, Object> changes = themeId == null || themeId.isBlank() ? Json.map(d.designJson()) : new LinkedHashMap<>();
        if (design != null && settings.bool("documents.allowCustomDesign")) {
            for (Map.Entry<String, Object> e : design.entrySet()) {
                if (!DESIGN_KEYS.contains(e.getKey())) {
                    continue;
                }
                if (e.getValue() == null || (e.getValue() instanceof String s && s.isBlank())) {
                    changes.remove(e.getKey());
                } else {
                    changes.put(e.getKey(), e.getValue());
                }
            }
        }
        Design resolved = Designs.resolve(theme, changes, d.brand(), d.footer());
        int pages = DocumentRenderer.pageCount(spec(d), resolved);
        GeneratedDocument saved = repository.save(new GeneratedDocument(d.id(), d.userId(), d.conversationId(), d.messageSeq(),
                d.title(), d.fileName(), d.specJson(), theme, Json.write(changes), d.brand(), d.footer(), pages, d.rows(),
                d.createdAt(), Instant.now(), d.expiresAt()));
        return info(saved);
    }

    // helpers

    private Design design(GeneratedDocument d, Map<String, Object> look) {
        Map<String, Object> changes = new LinkedHashMap<>(Json.map(d.designJson()));
        String theme = d.theme();
        if (look != null && !look.isEmpty()) {
            if (look.get("theme") instanceof String t && !t.isBlank()) {
                theme = pickTheme(t, d.theme());
                changes.clear();
            }
            if (settings.bool("documents.allowCustomDesign")) {
                for (Map.Entry<String, Object> e : look.entrySet()) {
                    if (DESIGN_KEYS.contains(e.getKey()) && e.getValue() != null) {
                        changes.put(e.getKey(), e.getValue());
                    }
                }
            }
        }
        return Designs.resolve(theme, changes, d.brand(), d.footer());
    }

    private DocSpec spec(GeneratedDocument d) {
        return new SpecParser(SpecParser.Limits.standard(), null, ZoneId.of("UTC")).parse(Json.map(d.specJson()));
    }

    /** A theme the administrator allows. Anything else falls back to the default and the document still gets made. */
    private String pickTheme(String asked, String fallbackPreference) {
        List<String> allowed = settings.list("documents.allowedThemes");
        String def = settings.text("documents.defaultTheme");
        for (String candidate : new String[]{asked, fallbackPreference, def, "garbigo"}) {
            if (candidate != null && !candidate.isBlank() && Designs.find(candidate).isPresent()
                    && (allowed.isEmpty() || allowed.contains(candidate))) {
                return candidate;
            }
        }
        return allowed.isEmpty() ? "garbigo" : allowed.get(0);
    }

    private static Map<String, Object> fromUser(Map<String, Object> u) {
        Map<String, Object> m = new LinkedHashMap<>();
        putIfText(m, "accent", u.get("doc.accent"));
        putIfText(m, "font", u.get("doc.font"));
        putIfText(m, "layout", u.get("doc.layout"));
        putIfText(m, "tableLook", u.get("doc.tableLook"));
        putIfText(m, "orientation", u.get("doc.orientation"));
        if (Boolean.TRUE.equals(u.get("doc.cover"))) {
            m.put("cover", true);
        }
        if (Boolean.FALSE.equals(u.get("doc.pageNumbers"))) {
            m.put("pageNumbers", false);
        }
        return m;
    }

    private static void putIfText(Map<String, Object> m, String key, Object v) {
        if (v instanceof String s && !s.isBlank()) {
            m.put(key, s);
        }
    }

    private void requireAllowed(AuthenticatedUser user) {
        if (!settings.bool("documents.enabled")) {
            throw new DocumentException("Making documents is switched off right now.", 503);
        }
        if (!Roles.ALL.contains(user.role()) || !settings.list("access.documentRoles").contains(user.role())) {
            throw new DocumentException("Your role cannot make documents here.", 403);
        }
    }

    /** Keeps each person's newest documents and removes the rest. */
    private void prune(String userId) {
        int max = Math.max(5, settings.integer("documents.maxPerUser"));
        try {
            if (repository.countByUserId(userId) > max) {
                List<GeneratedDocument> all = repository.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(0, max + 200));
                if (all.size() > max) {
                    repository.deleteAll(all.subList(max, all.size()));
                }
            }
        } catch (RuntimeException e) {
            log.warn("Could not tidy documents: {}", e.getClass().getSimpleName());
        }
    }

    private static ZoneId zone(String tz) {
        try {
            return tz == null || tz.isBlank() ? ZoneId.of("Africa/Nairobi") : ZoneId.of(tz);
        } catch (Exception e) {
            return ZoneId.of("Africa/Nairobi");
        }
    }

    private static String text(Object o) {
        return o instanceof String s ? s.strip() : "";
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return "";
    }
}
