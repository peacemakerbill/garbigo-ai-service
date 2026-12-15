package com.garbigo.ai.mail;

import jakarta.activation.DataHandler;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.util.ByteArrayDataSource;
import org.springframework.mail.javamail.MimeMessageHelper;

import java.util.Locale;

/**
 * How the Garbigo logo reaches an email.
 *
 * <p>Linked (recommended): with {@code EMAIL_ASSETS_BASE_URL} set, the HTML points at the hosted picture and nothing is
 * attached. Gmail lists any picture that travels inside an email as an attachment chip in the inbox, even an inline one.
 *
 * <p>Embedded (fallback): the picture is added as an inline part with a content id and no file name.
 */
final class InlineImage {

    private InlineImage() {
    }

    /** The hosted address without a trailing slash, or an empty string when linking is off or the value is not an http(s) address. */
    static String hostedBase(String raw) {
        String clean = raw == null ? "" : raw.strip().replaceAll("/+$", "");
        return clean.toLowerCase(Locale.ROOT).matches("^https?://\\S+$") ? clean : "";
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
