package com.garbigo.ai.mail;

import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.MessagingException;
import jakarta.mail.Transport;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.util.List;

/**
 * The plain Spring sender, plus the one thing auth-service's sender adds that matters here: when the server refuses the
 * first form of the password, it tries the next form and remembers which one worked. A password pasted with spaces,
 * with quotes or as one string signs in either way.
 */
public class FallbackMailSender extends JavaMailSenderImpl {

    private List<String> passwords = List.of();
    private int active;

    public synchronized void setPasswordCandidates(List<String> candidates) {
        this.passwords = candidates == null ? List.of() : List.copyOf(candidates);
        this.active = 0;
        if (!passwords.isEmpty()) {
            super.setPassword(passwords.get(0));
        }
    }

    @Override
    protected synchronized Transport connectTransport() throws MessagingException {
        if (passwords.size() < 2) {
            return super.connectTransport();
        }
        AuthenticationFailedException refused = null;
        for (int attempt = 0; attempt < passwords.size(); attempt++) {
            int index = (active + attempt) % passwords.size();
            super.setPassword(passwords.get(index));
            try {
                Transport transport = super.connectTransport();
                active = index;
                return transport;
            } catch (AuthenticationFailedException e) {
                refused = e;
            }
        }
        super.setPassword(passwords.get(active));
        throw refused;
    }
}
