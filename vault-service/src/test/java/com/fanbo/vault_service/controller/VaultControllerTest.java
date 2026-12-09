package com.fanbo.vault_service.controller;

import com.fanbo.vault_service.dto.VaultEntryResponse;
import com.fanbo.vault_service.security.JwtUtils;
import com.fanbo.vault_service.security.SecurityConfig;
import com.fanbo.vault_service.service.VaultService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

//kontroler + prawdziwa konfiguracja Spring Security (filtr JWT), serwis i JWT podmienione na mocki
@WebMvcTest(VaultController.class)
@Import(SecurityConfig.class)
class VaultControllerTest {

    private static final String USER = "jan@test.pl";
    private static final String TOKEN = "Bearer poprawny-token";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private VaultService vaultService;
    @MockitoBean
    private JwtUtils jwtUtils;

    @BeforeEach
    void setUp() {
        when(jwtUtils.validateJwtToken("poprawny-token")).thenReturn(true);
        when(jwtUtils.getUserNameFromJwtToken("poprawny-token")).thenReturn(USER);
    }

    //BEZ TOKENU - regresja: wczesniej /api/vault/** bylo permitAll i haslo dalo sie odczytac bez logowania

    @Test
    void getAll_shouldReturn401_withoutToken() throws Exception {
        mockMvc.perform(get("/api/vault/all")).andExpect(status().isUnauthorized());
    }

    @Test
    void getPassword_shouldReturn401_withoutToken() throws Exception {
        mockMvc.perform(get("/api/vault/1/password")).andExpect(status().isUnauthorized());
        verifyNoInteractions(vaultService);
    }

    @Test
    void getAll_shouldReturn401_withInvalidToken() throws Exception {
        mockMvc.perform(get("/api/vault/all").header("Authorization", "Bearer podrobiony"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void errorPage_shouldBePublic() throws Exception {
        //regresja: /error wymagal tokenu, wiec na prawdziwym serwerze kazde 400 (np. 11 tagow)
        //wracalo jako 401 i frontend wylogowywal uzytkownika; MockMvc nie robi przekierowania na /error,
        //dlatego sprawdzamy sama regule bezpieczenstwa
        mockMvc.perform(get("/error"))
                .andExpect(result -> org.assertj.core.api.Assertions
                        .assertThat(result.getResponse().getStatus()).isNotEqualTo(401));
    }

    //Z TOKENEM

    @Test
    void getAll_shouldReturnEntriesOfUserFromToken_withoutPasswords() throws Exception {
        when(vaultService.getAllEntriesByUser(USER)).thenReturn(List.of(VaultEntryResponse.builder()
                .id(1L).domainName("github.com").login("jan").tags(List.of("dev"))
                .createdAt(LocalDateTime.of(2026, 11, 3, 19, 5)).build()));

        mockMvc.perform(get("/api/vault/all").header("Authorization", TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].domainName").value("github.com"))
                .andExpect(jsonPath("$[0].tags[0]").value("dev"))
                //data jako tekst ISO - frontend tnie ja na "03.11.2026 19:05"
                .andExpect(jsonPath("$[0].createdAt").value("2026-11-03T19:05:00"))
                .andExpect(jsonPath("$[0].password").doesNotExist());
    }

    @Test
    void getPassword_shouldReturnDecryptedPassword_forOwner() throws Exception {
        when(vaultService.getUnencryptedEntryById(1L, USER)).thenReturn("tajne");

        mockMvc.perform(get("/api/vault/1/password").header("Authorization", TOKEN))
                .andExpect(status().isOk())
                .andExpect(content().string("tajne"));
    }

    @Test
    void getPassword_shouldReturn404_forEntryOfOtherUser() throws Exception {
        when(vaultService.getUnencryptedEntryById(1L, USER)).thenThrow(new NoSuchElementException());

        mockMvc.perform(get("/api/vault/1/password").header("Authorization", TOKEN))
                .andExpect(status().isNotFound());
    }

    @Test
    void add_shouldSaveForUserFromToken() throws Exception {
        mockMvc.perform(post("/api/vault/add").header("Authorization", TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"domainName":"github.com","login":"jan","password":"tajne","tags":["dev"]}
                                """))
                .andExpect(status().isOk());

        verify(vaultService).addNewVaultEntry(eq(USER), any());
    }

    @Test
    void add_shouldReturn400_whenRequiredFieldIsMissing() throws Exception {
        mockMvc.perform(post("/api/vault/add").header("Authorization", TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"domainName":"","login":"jan","password":"tajne"}
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(vaultService);
    }

    @Test
    void add_shouldReturn400_whenThereAreMoreThan10Tags() throws Exception {
        mockMvc.perform(post("/api/vault/add").header("Authorization", TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"domainName":"a","login":"b","password":"c","tags":["1","2","3","4","5","6","7","8","9","10","11"]}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void update_shouldReturn404_forEntryOfOtherUser() throws Exception {
        doThrow(new NoSuchElementException()).when(vaultService).updateEntry(eq(1L), eq(USER), any());

        mockMvc.perform(put("/api/vault/1").header("Authorization", TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"domainName":"github.com","login":"jan","password":"nowe"}
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_shouldUseUserFromToken() throws Exception {
        mockMvc.perform(delete("/api/vault/delete/1").header("Authorization", TOKEN))
                .andExpect(status().isOk());

        verify(vaultService).deleteEntry(1L, USER);
    }

    @Test
    void delete_shouldReturn404_forEntryOfOtherUser() throws Exception {
        doThrow(new NoSuchElementException()).when(vaultService).deleteEntry(1L, USER);

        mockMvc.perform(delete("/api/vault/delete/1").header("Authorization", TOKEN))
                .andExpect(status().isNotFound());
    }
}
