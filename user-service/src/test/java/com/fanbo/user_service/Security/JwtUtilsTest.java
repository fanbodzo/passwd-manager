package com.fanbo.user_service.Security;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class JwtUtilsTest {

    private static final String SECRET = "testowy-sekret-do-podpisywania-tokenow-min-32-bajty!";
    private static final String OTHER_SECRET = "zupelnie-inny-sekret-ktorym-podpisal-atakujacy-12345";

    private final JwtUtils jwtUtils = jwtUtils(SECRET, 60_000);

    @Test
    void generatedToken_shouldBeValid_andContainEmail() {
        String token = jwtUtils.generateJwtToken("jan@test.pl");

        assertThat(jwtUtils.validateJwtToken(token)).isTrue();
        assertThat(jwtUtils.getUserNameFromJwtToken(token)).isEqualTo("jan@test.pl");
    }

    @Test
    void validateJwtToken_shouldReject_tokenWithChangedPayload() {
        String token = jwtUtils.generateJwtToken("jan@test.pl");
        String[] parts = token.split("\\.");
        //podmieniamy tresc (np. inny email) zostawiajac stary podpis
        String forgedPayload = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"admin@test.pl\"}".getBytes());

        assertThat(jwtUtils.validateJwtToken(parts[0] + "." + forgedPayload + "." + parts[2])).isFalse();
    }

    @Test
    void validateJwtToken_shouldReject_tokenSignedWithOtherSecret() {
        String foreignToken = jwtUtils(OTHER_SECRET, 60_000).generateJwtToken("jan@test.pl");

        assertThat(jwtUtils.validateJwtToken(foreignToken)).isFalse();
    }

    @Test
    void validateJwtToken_shouldReject_expiredToken() {
        String expired = jwtUtils(SECRET, -1_000).generateJwtToken("jan@test.pl");

        assertThat(jwtUtils.validateJwtToken(expired)).isFalse();
    }

    @Test
    void validateJwtToken_shouldReject_garbage() {
        assertThat(jwtUtils.validateJwtToken("to-nie-jest-jwt")).isFalse();
        assertThat(jwtUtils.validateJwtToken("")).isFalse();
    }

    private static JwtUtils jwtUtils(String secret, int expirationMs) {
        JwtUtils utils = new JwtUtils();
        ReflectionTestUtils.setField(utils, "jwtSecret", secret);
        ReflectionTestUtils.setField(utils, "jwtExpirationMs", expirationMs);
        return utils;
    }
}
