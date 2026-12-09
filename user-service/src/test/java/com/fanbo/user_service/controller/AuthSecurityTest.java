package com.fanbo.user_service.controller;

import com.fanbo.user_service.Security.JwtUtils;
import com.fanbo.user_service.Security.UserDetailsServiceImpl;
import com.fanbo.user_service.client.MailServiceClient;
import com.fanbo.user_service.config.SecurityConfig;
import com.fanbo.user_service.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.User;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

//prawdziwy SecurityConfig + AuthTokenFilter: ktore endpointy sa publiczne, a ktore wymagaja JWT
@WebMvcTest(AuthController.class)
@Import(SecurityConfig.class)
class AuthSecurityTest {

    private static final String UNLOCK_BODY = """
            {"password":"haslo1234"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;
    @MockitoBean
    private JwtUtils jwtUtils;
    @MockitoBean
    private UserDetailsServiceImpl userDetailsService;
    @MockitoBean
    private MailServiceClient mailServiceClient;

    @BeforeEach
    void setUp() {
        when(jwtUtils.validateJwtToken("poprawny-token")).thenReturn(true);
        when(jwtUtils.getUserNameFromJwtToken("poprawny-token")).thenReturn("jan@test.pl");
        when(userDetailsService.loadUserByUsername("jan@test.pl"))
                .thenReturn(new User("jan@test.pl", "$2a$10$hash", List.of()));
    }

    @Test
    void login_shouldBePublic() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"jan@test.pl","password":"haslo1234"}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void errorPage_shouldBePublic() throws Exception {
        //regresja: /error wymagal tokenu, wiec na prawdziwym serwerze kazde 400 wracalo jako 401
        mockMvc.perform(post("/error"))
                .andExpect(result -> org.assertj.core.api.Assertions
                        .assertThat(result.getResponse().getStatus()).isNotEqualTo(401));
    }

    @Test
    void unlock_shouldReturn401_withoutToken() throws Exception {
        mockMvc.perform(post("/api/auth/unlock").contentType(MediaType.APPLICATION_JSON).content(UNLOCK_BODY))
                .andExpect(status().isUnauthorized());

        verify(authService, never()).verifyPassword(anyString(), anyString());
    }

    @Test
    void unlock_shouldReturn401_withForgedToken() throws Exception {
        mockMvc.perform(post("/api/auth/unlock").header("Authorization", "Bearer podrobiony")
                        .contentType(MediaType.APPLICATION_JSON).content(UNLOCK_BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unlock_shouldCheckPasswordOfUserFromToken() throws Exception {
        mockMvc.perform(post("/api/auth/unlock").header("Authorization", "Bearer poprawny-token")
                        .contentType(MediaType.APPLICATION_JSON).content(UNLOCK_BODY))
                .andExpect(status().isOk());

        verify(authService).verifyPassword("jan@test.pl", "haslo1234");
    }

    @Test
    void unlock_shouldReturn400_whenPasswordIsMissing() throws Exception {
        mockMvc.perform(post("/api/auth/unlock").header("Authorization", "Bearer poprawny-token")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());

        verify(authService, never()).verifyPassword(any(), any());
    }
}
