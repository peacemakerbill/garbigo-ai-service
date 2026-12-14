package com.garbigo.ai.mail;

import java.io.IOException;
import java.io.InputStream;

/**
 * The Garbigo logo that goes at the top of every email. It is a small PNG inside the service, sent as part of the email
 * itself (not as a link), so it shows in Gmail, Outlook and phone apps without anyone having to "load images".
 */
public final class BrandLogo {

    /** The name the email's HTML uses to point at the picture: src="cid:garbigo-logo". */
    public static final String CID = "garbigo-logo";

    private static final String RESOURCE = "/brand/garbigo-logo.png";

    private static volatile byte[] cached;
    private static volatile boolean tried;

    private BrandLogo() {
    }

    /** The PNG bytes, or null when the file is missing from the build (emails then go out without a logo). */
    public static byte[] png() {
        if (!tried) {
            synchronized (BrandLogo.class) {
                if (!tried) {
                    try (InputStream in = BrandLogo.class.getResourceAsStream(RESOURCE)) {
                        cached = in == null ? null : in.readAllBytes();
                    } catch (IOException e) {
                        cached = null;
                    }
                    tried = true;
                }
            }
        }
        return cached;
    }
}
