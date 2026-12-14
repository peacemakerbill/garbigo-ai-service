package com.garbigo.ai.controller;

import com.garbigo.ai.doc.Designs;
import com.garbigo.ai.dto.ToolInfo;
import com.garbigo.ai.mail.EmailLog;
import com.garbigo.ai.mail.MailService;
import com.garbigo.ai.security.AuthenticatedUser;
import com.garbigo.ai.settings.SettingsSchema;
import com.garbigo.ai.settings.SettingsService;
import com.garbigo.ai.tools.ToolRegistry;
import com.garbigo.ai.tools.ToolSpec;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Administrator controls for the assistant. The rules in SecurityConfig keep everything under /ai/admin to ADMIN. */
@RestController
@RequestMapping("/ai/admin")
public class AdminSettingsController {

    public record ChangeRequest(Map<String, Object> changes) {
    }

    public record TestMail(String to) {
    }

    private final SettingsService settings;
    private final ToolRegistry registry;
    private final MailService mail;

    public AdminSettingsController(SettingsService settings, ToolRegistry registry, MailService mail) {
        this.settings = settings;
        this.registry = registry;
        this.mail = mail;
    }

    @GetMapping("/settings")
    public ResponseEntity<Map<String, Object>> get() {
        return noStore(view());
    }

    @PutMapping("/settings")
    public ResponseEntity<Map<String, Object>> put(@AuthenticationPrincipal AuthenticatedUser admin, @RequestBody ChangeRequest body) {
        settings.saveAdmin(body == null || body.changes() == null ? Map.of() : body.changes(), admin.id());
        return noStore(view());
    }

    @DeleteMapping("/settings")
    public ResponseEntity<Map<String, Object>> reset(@AuthenticationPrincipal AuthenticatedUser admin) {
        settings.resetAdmin(admin.id());
        return noStore(view());
    }

    /** Every tool the assistant has, whoever may use it, so the access settings can name them. */
    @GetMapping("/tools")
    public ResponseEntity<List<Map<String, Object>>> tools() {
        List<String> off = settings.list("access.disabledTools");
        List<Map<String, Object>> out = registry.all().stream()
                .sorted(Comparator.comparing(ToolSpec::name))
                .map(t -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("name", t.name());
                    m.put("description", t.description());
                    m.put("risk", t.risk().name());
                    m.put("needsConfirmation", t.risk().needsConfirmation());
                    m.put("disabled", off.contains(t.name()));
                    return m;
                })
                .toList();
        return noStore(out);
    }

    @GetMapping("/mail")
    public ResponseEntity<MailService.Status> mailStatus() {
        return noStore(mail.status());
    }

    @PostMapping("/mail/test")
    public ResponseEntity<MailService.SendResult> mailTest(@AuthenticationPrincipal AuthenticatedUser admin,
                                                           @RequestBody(required = false) TestMail body) {
        return noStore(mail.sendTest(admin, body == null ? null : body.to()));
    }

    @GetMapping("/emails")
    public ResponseEntity<List<EmailLog>> emails(@RequestParam(required = false) String userId,
                                                 @RequestParam(defaultValue = "100") int limit) {
        return noStore(mail.recent(userId, limit));
    }

    private Map<String, Object> view() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("values", settings.adminValues());
        out.put("changed", settings.adminChanged());
        out.put("fields", SettingsSchema.describe(SettingsSchema.ADMIN));
        out.put("themes", Designs.describe());
        out.put("mail", mail.status());
        return out;
    }

    private static <T> ResponseEntity<T> noStore(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }
}
