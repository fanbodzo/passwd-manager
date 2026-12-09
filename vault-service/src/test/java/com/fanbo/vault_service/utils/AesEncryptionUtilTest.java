package com.fanbo.vault_service.utils;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.AEADBadTagException;
import java.security.SecureRandom;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AesEncryptionUtilTest {

    private AesEncryptionUtil aesEncryptionUtil;

    @BeforeEach
    void setUp() {
        aesEncryptionUtil = utilWithKey(randomKey());
    }

    @Test
    void encryptThenDecrypt_shouldReturnOriginalPassword() throws Exception {
        //polskie znaki i emoji - sprawdzamy ze UTF-8 przechodzi w obie strony
        String password = "Zażółć gęślą jaźń 🔑 123!";

        String encrypted = aesEncryptionUtil.encrypt(password);

        assertThat(aesEncryptionUtil.decrypt(encrypted)).isEqualTo(password);
    }

    @Test
    void encrypt_shouldNotContainPlainPassword() throws Exception {
        String encrypted = aesEncryptionUtil.encrypt("moje-tajne-haslo");

        assertThat(encrypted).doesNotContain("moje-tajne-haslo");
    }

    @Test
    void encrypt_shouldStoreIvAndCiphertextWithTagSeparatedByColon() throws Exception {
        String[] parts = aesEncryptionUtil.encrypt("haslo").split(":");

        assertThat(parts).hasSize(2);
        //IV dla GCM ma 12 bajtow
        assertThat(Base64.getDecoder().decode(parts[0])).hasSize(12);
        //"haslo" ma 5 bajtow + 16 bajtow znacznika uwierzytelniajacego
        assertThat(Base64.getDecoder().decode(parts[1])).hasSize(5 + 16);
    }

    @Test
    void encrypt_shouldGiveDifferentResult_forTheSamePassword() throws Exception {
        //losowy IV przy kazdym szyfrowaniu - te same hasla w bazie nie wygladaja tak samo
        String first = aesEncryptionUtil.encrypt("to-samo-haslo");
        String second = aesEncryptionUtil.encrypt("to-samo-haslo");

        assertThat(first).isNotEqualTo(second);
        assertThat(aesEncryptionUtil.decrypt(first)).isEqualTo(aesEncryptionUtil.decrypt(second));
    }

    @Test
    void decrypt_shouldFail_whenKeyIsDifferent() throws Exception {
        String encrypted = aesEncryptionUtil.encrypt("haslo-do-banku");
        AesEncryptionUtil otherKey = utilWithKey(randomKey());

        //GCM zawsze to wykrywa (w CBC zly klucz czasem dawal po prostu smieci)
        assertThatThrownBy(() -> otherKey.decrypt(encrypted)).isInstanceOf(AEADBadTagException.class);
    }

    @Test
    void decrypt_shouldFail_whenCiphertextWasModifiedInDatabase() throws Exception {
        String[] parts = aesEncryptionUtil.encrypt("haslo-do-banku").split(":");
        byte[] ciphertext = Base64.getDecoder().decode(parts[1]);
        ciphertext[0] ^= 1; //atakujacy z dostepem do bazy zmienia jeden bit
        String tampered = parts[0] + ":" + Base64.getEncoder().encodeToString(ciphertext);

        assertThatThrownBy(() -> aesEncryptionUtil.decrypt(tampered)).isInstanceOf(AEADBadTagException.class);
    }

    @Test
    void decrypt_shouldFail_whenIvWasModified() throws Exception {
        String[] parts = aesEncryptionUtil.encrypt("haslo-do-banku").split(":");
        byte[] iv = Base64.getDecoder().decode(parts[0]);
        iv[0] ^= 1;
        String tampered = Base64.getEncoder().encodeToString(iv) + ":" + parts[1];

        assertThatThrownBy(() -> aesEncryptionUtil.decrypt(tampered)).isInstanceOf(AEADBadTagException.class);
    }

    private static AesEncryptionUtil utilWithKey(String key) {
        AesEncryptionUtil util = new AesEncryptionUtil();
        ReflectionTestUtils.setField(util, "encryptionKey", key);
        return util;
    }

    private static String randomKey() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        return Base64.getEncoder().encodeToString(key);
    }
}
