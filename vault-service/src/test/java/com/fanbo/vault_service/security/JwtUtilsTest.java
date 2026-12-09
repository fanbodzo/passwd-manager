package com.fanbo.vault_service.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;

//vault-service tylko sprawdza tokeny wydane przez user-service (wspolny jwt.secret)
class JwtUtilsTest {

    private static final String SECRET = "testowy-sekret-do-podpisywania-tokenow-min-32-bajty!";

    private final JwtUtils jwtUtils = new JwtUtils();

    JwtUtilsTest() {
        ReflectionTestUtils.setField(jwtUtils, "jwtSecret", SECRET);
        ReflectionTestUtils.setField(jwtUtils, "jwtExpirationMs", 60_000);
    }

    @Test
    void shouldAcceptTokenFromUserService_andReadEmail() {
        String token = token(SECRET, "jan@test.pl", 60_000);

        assertThat(jwtUtils.validateJwtToken(token)).isTrue();
        assertThat(jwtUtils.getUserNameFromJwtToken(token)).isEqualTo("jan@test.pl");
    }

    @Test
    void shouldRejectTokenSignedWithOtherSecret() {
        assertThat(jwtUtils.validateJwtToken(token("inny-sekret-atakujacego-ktory-ma-ponad-32-bajty", "jan@test.pl", 60_000)))
                .isFalse();
    }

    @Test
    void shouldRejectExpiredToken() {
        assertThat(jwtUtils.validateJwtToken(token(SECRET, "jan@test.pl", -1_000))).isFalse();
    }

    @Test
    void shouldRejectGarbage() {
        assertThat(jwtUtils.validateJwtToken("abc.def.ghi")).isFalse();
    }

    //tak samo jak JwtUtils.generateJwtToken w user-service
    private static String token(String secret, String email, long validForMs) {
        return Jwts.builder()
                .subject(email)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + validForMs))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes()))
                .compact();
    }
}
