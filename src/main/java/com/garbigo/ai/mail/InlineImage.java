package com.garbigo.ai.mail;

import jakarta.activation.DataHandler;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.util.ByteArrayDataSource;
import org.springframework.mail.javamail.MimeMessageHelper;

/**
 * Adds a picture to an email the way mail clients expect an embedded image: inline, with a content id and no file name.
 *
 * <p>Spring's {@code addInline} gives every part the file name "inline", and Gmail lists any part that has a file name as
 * an attachment, so the inbox showed a paperclip chip called "inline" under the subject. A part without a file name is only
 * ever drawn where the HTML points at it with {@code src="cid:..."}.
 */
final class InlineImage {

    private InlineImage() {
    }

    static void add(MimeMessageHelper helper, String contentId, byte[] bytes, String mime) throws MessagingException {
        MimeBodyPart part = new MimeBodyPart();
        part.setDataHandler(new DataHandler(new ByteArrayDataSource(bytes, mime)));
        part.setContentID("<" + contentId + ">");
        part.setDisposition(MimeBodyPart.INLINE);
        part.setHeader("Content-Transfer-Encoding", "base64");
        helper.getMimeMultipart().addBodyPart(part);
    }
}
