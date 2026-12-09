package com.fanbo.mail_service.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;

@Component
@RequiredArgsConstructor
public class CodeGenerator {
    //SecureRandom zamiast Random - kolejne wyniki zwyklego Random da sie przewidziec, a to kod logowania
    private final SecureRandom random = new SecureRandom();

    public String generateCode(){
        StringBuilder code = new StringBuilder();

        for (int i = 0; i < 6; i++) {
            code.append(random.nextInt(10));
        }

        return code.toString();
    }
}
