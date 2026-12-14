package com.garbigo.ai.mail;

import java.util.List;

/** What the assistant or the app asks to be sent. Attachments name documents the person owns. */
public record EmailRequest(
        List<String> to,
        String subject,
        String heading,
        String body,
        List<String> details,
        String template,
        String tone,
        List<String> documentIds,
        List<String> formats,
        boolean copyMe) {
}
