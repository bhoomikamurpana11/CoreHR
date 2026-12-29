package com.vinny.coreHr.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import java.security.SecureRandom;

@Service
public class EmailService {
    private final JavaMailSender sender;
    @Value("${spring.mail.username:}") private String from;
    private final SecureRandom random = new SecureRandom();
    public EmailService(JavaMailSender sender){this.sender=sender;}
    public void sendMail(String email,String password) {
        send(email,"Hirearchy: Your temporary credentials","Email: "+email+"\nTemporary password: "+password+"\nSign in and change your password before accessing CoreHR.");
    }
    public void send(String email,String subject,String body) {
        SimpleMailMessage message=new SimpleMailMessage();
        if(from!=null&&!from.isBlank()) message.setFrom(from);
        message.setTo(email); message.setSubject(subject); message.setText(body); sender.send(message);
    }
    public String generatePassword() {
        String characters="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789@#$%&*";
        StringBuilder password=new StringBuilder();
        for(int i=0;i<16;i++) password.append(characters.charAt(random.nextInt(characters.length())));
        return password.toString();
    }
}
