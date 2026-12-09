package com.fanbo.user_service.controller;

import com.fanbo.user_service.dto.LoginRequest;
import com.fanbo.user_service.dto.RegisterRequest;
import com.fanbo.user_service.dto.UnlockRequest;
import com.fanbo.user_service.dto.ValidateOtpRequest;
import com.fanbo.user_service.service.AccountLockedException;
import com.fanbo.user_service.service.AuthService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private AuthService authService;

    @InjectMocks
    private AuthController authController;

    //REGISTER

    @Test
    void register_shouldReturn200_whenUserIsNew() {
        var response = authController.register(new RegisterRequest("Jan", "haslo1234", "jan@test.pl"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void register_shouldReturn400_whenEmailIsTaken() {
        doThrow(new IllegalStateException("Email already in use")).when(authService).register(any());

        var response = authController.register(new RegisterRequest("Jan", "haslo1234", "jan@test.pl"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo("Email already in use");
    }

    //LOGIN

    @Test
    void login_shouldReturn401_whenPasswordIsWrong() {
        when(authService.login(any())).thenThrow(new BadCredentialsException("bad"));

        var response = authController.login(new LoginRequest("jan@test.pl", "zle"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void loginVerify_shouldReturnJwt_whenOtpIsValid() {
        when(authService.loginVerify(any())).thenReturn("jwt-token");

        var response = authController.loginVerify(new ValidateOtpRequest("jan@test.pl", "123456"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo("jwt-token");
    }

    @Test
    void loginVerify_shouldReturn401_whenOtpIsInvalid() {
        when(authService.loginVerify(any())).thenThrow(new RuntimeException("invalid code"));

        var response = authController.loginVerify(new ValidateOtpRequest("jan@test.pl", "000000"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void login_shouldReturn429_whenAccountIsLocked() {
        when(authService.login(any())).thenThrow(new AccountLockedException(LocalDateTime.now().plusMinutes(5)));

        var response = authController.login(new LoginRequest("jan@test.pl", "haslo1234"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void loginVerify_shouldReturn429_whenAccountIsLocked() {
        when(authService.loginVerify(any())).thenThrow(new AccountLockedException(LocalDateTime.now().plusMinutes(5)));

        var response = authController.loginVerify(new ValidateOtpRequest("jan@test.pl", "000000"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    //UNLOCK

    @Test
    void unlock_shouldReturn200_andUseEmailFromToken_whenPasswordMatches() {
        var response = authController.unlock(new UnlockRequest("haslo1234"), authenticated("jan@test.pl"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(authService).verifyPassword("jan@test.pl", "haslo1234");
    }

    @Test
    void unlock_shouldReturn403_whenPasswordIsWrong() {
        doThrow(new BadCredentialsException("bad")).when(authService).verifyPassword(any(), any());

        var response = authController.unlock(new UnlockRequest("zle-haslo"), authenticated("jan@test.pl"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    private static Authentication authenticated(String email) {
        return new UsernamePasswordAuthenticationToken(email, null, List.of());
    }
}
