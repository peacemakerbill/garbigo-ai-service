package com.garbigo.ai.controller;

import com.garbigo.ai.doc.DocumentRenderer;
import com.garbigo.ai.document.DocInfo;
import com.garbigo.ai.document.DocumentService;
import com.garbigo.ai.document.GeneratedDocument;
import com.garbigo.ai.exception.ApiException;
import com.garbigo.ai.mail.EmailRequest;
import com.garbigo.ai.mail.MailService;
import com.garbigo.ai.security.AuthenticatedUser;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The documents the assistant made for the signed-in person. Every call is scoped to the owner, so nobody can fetch
 * somebody else's file by guessing an id.
 */
@RestController
@RequestMapping("/ai/documents")
public class DocumentController {

    private static final List<String> LOOK_KEYS = List.of("theme", "accent", "font", "layout", "tableLook", "orientation",
            "cover", "pageNumbers", "zebra", "footer", "brand");

    private final DocumentService documents;
    private final MailService mail;

    public DocumentController(DocumentService documents, MailService mail) {
        this.documents = documents;
        this.mail = mail;
    }

    public record RestyleRequest(String theme, Map<String, Object> design) {
    }

    public record SendRequest(List<String> to, String subject, String body, String template, List<String> formats,
                              Boolean copyMe) {
    }

    @GetMapping
    public ResponseEntity<List<DocInfo>> list(@AuthenticationPrincipal AuthenticatedUser user,
                                              @RequestParam(defaultValue = "50") int limit) {
        return noStore(documents.list(user.id(), null, Math.max(1, Math.min(limit, 200))));
    }

    @GetMapping("/formats")
    public ResponseEntity<List<DocInfo.Format>> formats() {
        return noStore(documents.formats());
    }

    @GetMapping("/{id}")
    public ResponseEntity<DocInfo> one(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        return noStore(documents.info(documents.require(id, user.id())));
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<byte[]> download(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
                                           @RequestParam(defaultValue = "pdf") String format,
                                           @RequestParam Map<String, String> query) {
        DocumentRenderer.Rendered file = documents.render(id, user.id(), format, look(query));
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.fileName(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(file.mime()))
                .body(file.bytes());
    }

    @GetMapping("/{id}/preview")
    public ResponseEntity<byte[]> preview(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
                                          @RequestParam(defaultValue = "420") int width,
                                          @RequestParam Map<String, String> query) {
        byte[] png = documents.preview(id, user.id(), width, look(query));
        if (png == null) {
            return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.IMAGE_PNG)
                .body(png);
    }

    @PostMapping("/{id}/restyle")
    public ResponseEntity<DocInfo> restyle(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
                                           @RequestBody RestyleRequest body) {
        return noStore(documents.restyle(id, user.id(), body == null ? null : body.theme(), body == null ? null : body.design()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> delete(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        documents.delete(id, user.id());
        return noStore(Map.of("deleted", true));
    }

    /** The "email this" button. Pressing it is the person's own decision, so there is no second confirmation card. */
    @PostMapping("/{id}/email")
    public ResponseEntity<MailService.SendResult> email(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
                                                        @RequestBody SendRequest body) {
        if (body == null || body.to() == null || body.to().isEmpty()) {
            throw ApiException.badRequest("Give at least one email address to send this to.");
        }
        GeneratedDocument d = documents.require(id, user.id());
        String subject = body.subject() == null || body.subject().isBlank() ? d.title() : body.subject();
        String text = body.body() == null || body.body().isBlank()
                ? "Please find \"" + d.title() + "\" attached."
                : body.body();
        List<String> formats = body.formats() == null || body.formats().isEmpty() ? List.of("pdf") : body.formats();
        EmailRequest req = new EmailRequest(body.to(), subject, null, text, null, body.template(), null,
                List.of(d.id()), formats, Boolean.TRUE.equals(body.copyMe()));
        return noStore(mail.send(user, req));
    }

    /** Reads the look parameters out of a query string. Booleans and unknown keys are handled here, the rest in the service. */
    static Map<String, Object> look(Map<String, String> query) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (String key : LOOK_KEYS) {
            String v = query.get(key);
            if (v == null || v.isBlank()) {
                continue;
            }
            if (v.equals("true") || v.equals("false")) {
                out.put(key, Boolean.parseBoolean(v));
            } else {
                out.put(key, v.length() > 200 ? v.substring(0, 200) : v);
            }
        }
        return out;
    }

    private static <T> ResponseEntity<T> noStore(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }
}
