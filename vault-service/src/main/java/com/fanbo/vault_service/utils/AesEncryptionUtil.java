package com.fanbo.vault_service.utils;

import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

// AES-GCM = szyfrowanie uwierzytelnione: oprocz szyfrowania dokleja 128-bitowy znacznik,
// wiec kazda zmiana szyfrogramu w bazie (albo zly klucz) konczy sie wyjatkiem zamiast smieci
@Component
public class AesEncryptionUtil {

    private static final int IV_LENGTH_BYTES = 12;   // 96 bitow - zalecana dlugosc IV dla GCM
    private static final int TAG_LENGTH_BITS = 128;  // dlugosc znacznika uwierzytelniajacego

    @Value("${vault.encryption.key}")
    private String encryptionKey;

    private SecretKeySpec getKey() {
        byte[] keyBytes = Base64.getDecoder().decode(encryptionKey);
        return new SecretKeySpec(keyBytes, "AES");
    }

    public String encrypt(String plainText) throws Exception {
        // losowy IV przy kazdym szyfrowaniu - w GCM ten sam IV dwa razy z tym samym kluczem to powazny blad
        byte[] iv = new byte[IV_LENGTH_BYTES];
        new SecureRandom().nextBytes(iv);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getKey(), new GCMParameterSpec(TAG_LENGTH_BITS, iv));

        // wynik = szyfrogram + znacznik (ostatnie 16 bajtow)
        byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

        // zapisz iv:zaszyfrowany_tekst
        String ivBase64 = Base64.getEncoder().encodeToString(iv);
        String encryptedBase64 = Base64.getEncoder().encodeToString(encrypted);
        return ivBase64 + ":" + encryptedBase64;
    }

    public String decrypt(String encryptedText) throws Exception {
        // rozdziel iv i tekst
        String[] parts = encryptedText.split(":");
        byte[] iv = Base64.getDecoder().decode(parts[0]);
        byte[] encrypted = Base64.getDecoder().decode(parts[1]);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, getKey(), new GCMParameterSpec(TAG_LENGTH_BITS, iv));

        // doFinal sprawdza znacznik - podmieniony szyfrogram albo zly klucz -> AEADBadTagException
        byte[] decrypted = cipher.doFinal(encrypted);
        return new String(decrypted, StandardCharsets.UTF_8);
    }
}
