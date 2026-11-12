package com.navigastro.backend.service;

import com.navigastro.backend.exception.ApiException;
import com.navigastro.backend.exception.ErrorCode;
import java.util.Properties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Service;

/**
 * Değerlendirme e-postasını SMTP ile gönderir (MAIL_HOST, MAIL_PORT, MAIL_USERNAME, MAIL_PASSWORD, MAIL_FROM).
 * MAIL_HOST yoksa: geliştirme/testte mail gönderilmez, içeriği log'a yazılır (yerelde gerçek mail atılmasın);
 * canlıda ise gönderim başarısız sayılır ki değerlendirme sessizce kaybolmasın.
 */
@Service
@Slf4j
public class FeedbackMailService {

    private final JavaMailSenderImpl sender;
    private final Environment environment;
    private final String from;

    public FeedbackMailService(
            Environment environment,
            @Value("${navigastro.mail.host:}") String host,
            @Value("${navigastro.mail.port:587}") int port,
            @Value("${navigastro.mail.username:}") String username,
            @Value("${navigastro.mail.password:}") String password,
            @Value("${navigastro.mail.from:}") String from) {
        this.environment = environment;
        this.from = from.isBlank() ? (username.isBlank() ? "noreply@navigastro.local" : username) : from;
        if (host.isBlank()) {
            this.sender = null;
            return;
        }
        JavaMailSenderImpl s = new JavaMailSenderImpl();
        s.setHost(host);
        s.setPort(port);
        Properties props = s.getJavaMailProperties();
        // Takılı kalan SMTP sunucusu müşterinin isteğini sonsuza dek bekletmesin.
        props.put("mail.smtp.connectiontimeout", "5000");
        props.put("mail.smtp.timeout", "8000");
        props.put("mail.smtp.writetimeout", "8000");
        if (!username.isBlank()) {
            s.setUsername(username);
            s.setPassword(password);
            props.put("mail.smtp.auth", "true");
        }
        if (port == 465) {
            props.put("mail.smtp.ssl.enable", "true");
        } else {
            props.put("mail.smtp.starttls.enable", "true");
        }
        this.sender = s;
    }

    public void send(String to, String subject, String body) {
        if (sender == null) {
            if (environment.acceptsProfiles(Profiles.of("prod"))) {
                log.error("Değerlendirme e-postası gönderilemedi: MAIL_HOST tanımlı değil");
                throw new FeedbackSendException();
            }
            log.info("[DEV] Değerlendirme e-postası (gönderilmedi)\nKime: {}\nKonu: {}\n\n{}", to, subject, body);
            return;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            sender.send(message);
        } catch (RuntimeException e) {
            log.error("Değerlendirme e-postası gönderilemedi", e);
            throw new FeedbackSendException();
        }
    }

    /** Müşteriye "tekrar dene" dedirten, sunucu kaynaklı gönderim hatası. */
    static class FeedbackSendException extends ApiException {
        FeedbackSendException() {
            super(ErrorCode.FEEDBACK_SEND_FAILED, "Değerlendirme şu anda gönderilemedi", null);
        }

        @Override
        public HttpStatus status() {
            return HttpStatus.SERVICE_UNAVAILABLE;
        }
    }
}
