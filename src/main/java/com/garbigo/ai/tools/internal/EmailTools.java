package com.garbigo.ai.tools.internal;

import com.garbigo.ai.mail.EmailException;
import com.garbigo.ai.mail.EmailRequest;
import com.garbigo.ai.mail.MailService;
import com.garbigo.ai.security.AuthenticatedUser;
import com.garbigo.ai.tools.AssistantTools;
import com.garbigo.ai.tools.InternalToolHandler;
import com.garbigo.ai.tools.ToolContext;
import com.garbigo.ai.tools.ToolOutcome;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Runs send_email, after the person has confirmed it on the card. */
@Component
public class EmailTools implements InternalToolHandler {

    private final MailService mail;

    public EmailTools(MailService mail) {
        this.mail = mail;
    }

    @Override
    public Set<String> names() {
        return Set.of(AssistantTools.SEND_EMAIL);
    }

    @Override
    public String precheck(String tool, Map<String, Object> args, AuthenticatedUser user) {
        try {
            mail.precheck(user, request(args));
            return null;
        } catch (EmailException e) {
            return e.getMessage();
        }
    }

    @Override
    public ToolOutcome run(String tool, Map<String, Object> args, AuthenticatedUser user, ToolContext context) {
        try {
            MailService.SendResult r = mail.send(user, request(args));
            return ToolOutcome.success(r.message() + " Tell the person it was sent.");
        } catch (EmailException e) {
            return ToolOutcome.failure(e.status(), e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private static EmailRequest request(Map<String, Object> a) {
        return new EmailRequest(
                list(a.get("to")),
                text(a.get("subject")),
                text(a.get("heading")),
                text(a.get("body")),
                list(a.get("details")),
                text(a.get("template")),
                text(a.get("tone")),
                list(a.get("document_ids")),
                list(a.get("attach_formats")),
                Boolean.TRUE.equals(a.get("copy_me")));
    }

    private static List<String> list(Object o) {
        return o instanceof List<?> l ? l.stream().map(String::valueOf).toList() : List.of();
    }

    private static String text(Object o) {
        return o instanceof String s ? s : "";
    }
}
