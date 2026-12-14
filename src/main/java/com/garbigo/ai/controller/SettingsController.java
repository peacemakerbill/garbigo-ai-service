package com.garbigo.ai.controller;

import com.garbigo.ai.doc.Designs;
import com.garbigo.ai.document.DocumentService;
import com.garbigo.ai.mail.MailService;
import com.garbigo.ai.security.AuthenticatedUser;
import com.garbigo.ai.settings.SettingsSchema;
import com.garbigo.ai.settings.SettingsService;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A person's own settings for the assistant. The app draws the screen from the fields returned here. */
@RestController
@RequestMapping("/ai/settings")
public class SettingsController {

    public record ChangeRequest(Map<String, Object> changes) {
    }

    private final SettingsService settings;
    private final DocumentService documents;
    private final MailService mail;

    public SettingsController(SettingsService settings, DocumentService documents, MailService mail) {
        this.settings = settings;
        this.documents = documents;
        this.mail = mail;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> get(@AuthenticationPrincipal AuthenticatedUser user) {
        return noStore(view(user));
    }

    @PutMapping
    public ResponseEntity<Map<String, Object>> put(@AuthenticationPrincipal AuthenticatedUser user, @RequestBody ChangeRequest body) {
        settings.saveUser(user.id(), body == null || body.changes() == null ? Map.of() : body.changes());
        return noStore(view(user));
    }

    @DeleteMapping
    public ResponseEntity<Map<String, Object>> reset(@AuthenticationPrincipal AuthenticatedUser user) {
        settings.resetUser(user.id());
        return noStore(view(user));
    }

    private Map<String, Object> view(AuthenticatedUser user) {
        List<String> allowed = settings.list("documents.allowedThemes");
        List<Map<String, Object>> themes = Designs.describe().stream()
                .filter(t -> allowed.isEmpty() || allowed.contains(String.valueOf(t.get("id"))))
                .toList();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("values", settings.userValues(user.id()));
        out.put("fields", SettingsSchema.describe(SettingsSchema.USER));
        out.put("themes", themes);
        out.put("formats", documents.formats());
        out.put("allowCustomDesign", settings.bool("documents.allowCustomDesign"));
        out.put("emailAvailable", mail.available(user.role()));
        return out;
    }

    private static <T> ResponseEntity<T> noStore(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }
}
