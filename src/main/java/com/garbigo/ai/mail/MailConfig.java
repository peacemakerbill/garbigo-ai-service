package com.garbigo.ai.mail;

import com.garbigo.ai.config.AiProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Properties;

/** Builds the mail sender from MAIL_HOST, MAIL_PORT, MAIL_USERNAME and MAIL_PASSWORD, the names auth-service uses. */
@Configuration
public class MailConfig {

    private static final Logger log = LoggerFactory.getLogger(MailConfig.class);

    @Bean
    FallbackMailSender garbigoMailSender(AiProperties props) {
        AiProperties.Mail mail = props.mail();
        FallbackMailSender sender = new FallbackMailSender();
        sender.setHost(mail.host());
        sender.setPort(mail.port());
        sender.setProtocol("smtp");
        sender.setDefaultEncoding("UTF-8");
        sender.setUsername(MailCredentials.cleanUsername(mail.username()));
        List<String> candidates = MailCredentials.passwordCandidates(mail.password(), mail.host());
        sender.setPasswordCandidates(candidates);

        Properties p = new Properties();
        p.setProperty("mail.smtp.auth", "true");
        if (mail.port() == 465) {
            p.setProperty("mail.smtp.ssl.enable", "true");
        } else {
            p.setProperty("mail.smtp.starttls.enable", "true");
        }
        p.setProperty("mail.smtp.connectiontimeout", "5000");
        p.setProperty("mail.smtp.timeout", "10000");
        p.setProperty("mail.smtp.writetimeout", "10000");
        p.setProperty("mail.smtp.localhost", mail.heloName() == null || mail.heloName().isBlank() ? "garbigo-ai" : mail.heloName());
        sender.setJavaMailProperties(p);

        if (mail.configured()) {
            log.info("MAIL: email is set up ({}:{}).", mail.host(), mail.port());
        } else {
            log.info("MAIL: email is not set up. Add MAIL_USERNAME and MAIL_PASSWORD to let the assistant send email.");
        }
        return sender;
    }
}
