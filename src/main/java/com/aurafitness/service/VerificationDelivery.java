package com.aurafitness.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class VerificationDelivery {
    private final ObjectProvider<JavaMailSender> sender;
    private final boolean inline;
    private final String from;
    public VerificationDelivery(ObjectProvider<JavaMailSender> sender,
                                @Value("${app.verification.inline-token:false}") boolean inline,
                                @Value("${app.verification.from:no-reply@aura.local}") String from) {
        this.sender=sender; this.inline=inline; this.from=from;
    }
    public boolean inline() { return inline; }
    public void send(String email,String token) {
        if(inline) return;
        JavaMailSender mail=sender.getIfAvailable();
        if(mail==null) throw new com.aurafitness.exception.CoachingException(HttpStatus.SERVICE_UNAVAILABLE,"EMAIL_UNAVAILABLE","Email delivery is not configured");
        SimpleMailMessage message=new SimpleMailMessage();
        message.setFrom(from); message.setTo(email); message.setSubject("Verify your AURA Fitness email");
        message.setText("Use this one-time token with POST /api/v1/auth/verify-email within 24 hours: "+token);
        try { mail.send(message); }
        catch(MailException exception) { throw new com.aurafitness.exception.CoachingException(HttpStatus.SERVICE_UNAVAILABLE,"EMAIL_UNAVAILABLE","Email delivery failed"); }
    }
}
