package com.fanbo.mail_service.service;

import com.fanbo.mail_service.dto.ValidateOtpRequest;
import com.fanbo.mail_service.entity.EmailDetails;
import com.fanbo.mail_service.entity.OtpToken;
import com.fanbo.mail_service.repository.OtpTokenRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OtpServiceTest {

    private static final String EMAIL = "jan@test.pl";
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 1, 15, 12, 0);

    @Mock
    private OtpTokenRepository otpTokenRepository;
    @Mock
    private CodeGenerator codeGenerator;
    @Mock
    private EmailServiceImpl emailService;

    @InjectMocks
    private OtpService otpService;

    //GENEROWANIE

    @Test
    void generateCodeAndSave_shouldSaveUnusedTokenValidFor2Minutes() {
        when(codeGenerator.generateCode()).thenReturn("123456");
        LocalDateTime before = LocalDateTime.now();

        otpService.generateCodeAndSave(EMAIL);

        ArgumentCaptor<OtpToken> captor = ArgumentCaptor.forClass(OtpToken.class);
        verify(otpTokenRepository).save(captor.capture());
        OtpToken token = captor.getValue();
        assertThat(token.getEmail()).isEqualTo(EMAIL);
        assertThat(token.getCode()).isEqualTo("123456");
        assertThat(token.getUsed()).isFalse();
        assertThat(token.getExpireTime()).isBetween(before.plusMinutes(2), LocalDateTime.now().plusMinutes(2));
    }

    @Test
    void generateCodeAndSave_shouldSendEmailWithCode() {
        when(codeGenerator.generateCode()).thenReturn("123456");

        otpService.generateCodeAndSave(EMAIL);

        ArgumentCaptor<EmailDetails> captor = ArgumentCaptor.forClass(EmailDetails.class);
        verify(emailService).sendEmail(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo(EMAIL);
        assertThat(captor.getValue().getContent()).contains("123456");
    }

    //WALIDACJA

    @Test
    void validateCode_shouldReturnTrue_andMarkTokenAsUsed_whenCodeIsValid() {
        OtpToken token = token(false, NOW.plusMinutes(1));
        when(otpTokenRepository.findByEmailAndCode(EMAIL, "123456")).thenReturn(Optional.of(token));

        assertThat(otpService.validateCode(request("123456"), NOW)).isTrue();

        //kod jednorazowy - po uzyciu nie moze zadzialac drugi raz
        assertThat(token.getUsed()).isTrue();
        verify(otpTokenRepository).save(token);
    }

    @Test
    void validateCode_shouldReturnFalse_whenCodeDoesNotExist() {
        when(otpTokenRepository.findByEmailAndCode(EMAIL, "000000")).thenReturn(Optional.empty());

        assertThat(otpService.validateCode(request("000000"), NOW)).isFalse();
        verify(otpTokenRepository, never()).save(any());
    }

    @Test
    void validateCode_shouldReturnFalse_whenCodeWasAlreadyUsed() {
        when(otpTokenRepository.findByEmailAndCode(EMAIL, "123456")).thenReturn(Optional.of(token(true, NOW.plusMinutes(1))));

        assertThat(otpService.validateCode(request("123456"), NOW)).isFalse();
    }

    @Test
    void validateCode_shouldReturnFalse_whenCodeExpired() {
        when(otpTokenRepository.findByEmailAndCode(EMAIL, "123456")).thenReturn(Optional.of(token(false, NOW.minusSeconds(1))));

        assertThat(otpService.validateCode(request("123456"), NOW)).isFalse();
        verify(otpTokenRepository, never()).save(any());
    }

    private static ValidateOtpRequest request(String code) {
        return new ValidateOtpRequest(EMAIL, code);
    }

    private static OtpToken token(boolean used, LocalDateTime expireTime) {
        return OtpToken.builder().email(EMAIL).code("123456").used(used).expireTime(expireTime).build();
    }
}
