package br.com.ecommerce.backend.service;

import lombok.RequiredArgsConstructor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    public void sendPasswordResetEmail(String to, String token) {
        String link = "http://localhost:5173/reset-password?token=" + token;

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom("no-reply@ecommerce.local");
        message.setTo(to);
        message.setSubject("Password reset");
        message.setText("Click the link below to reset your password:\n\n"
                + link
                + "\n\nThis link expires in 1 hour.");

        mailSender.send(message);
    }
}
