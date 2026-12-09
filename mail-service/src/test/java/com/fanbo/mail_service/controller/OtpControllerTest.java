package com.fanbo.mail_service.controller;

import com.fanbo.mail_service.dto.ValidateOtpRequest;
import com.fanbo.mail_service.service.OtpService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OtpControllerTest {

    @Mock
    private OtpService otpService;

    @InjectMocks
    private OtpController otpController;

    @Test
    void validate_shouldReturn200_whenCodeIsValid() {
        when(otpService.validateCode(any(), any())).thenReturn(true);

        var response = otpController.validate(new ValidateOtpRequest("jan@test.pl", "123456"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void validate_shouldReturn400_whenCodeIsInvalid() {
        //regresja: validateCode zwraca false (nie rzuca wyjatku), a kontroler kiedys to ignorowal
        //i odpowiadal 200 - przez to user-service wydawal JWT dla dowolnego kodu
        when(otpService.validateCode(any(), any())).thenReturn(false);

        var response = otpController.validate(new ValidateOtpRequest("jan@test.pl", "000000"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void validate_shouldReturn400_whenServiceFails() {
        when(otpService.validateCode(any(), any())).thenThrow(new RuntimeException("baza nie dziala"));

        var response = otpController.validate(new ValidateOtpRequest("jan@test.pl", "123456"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
