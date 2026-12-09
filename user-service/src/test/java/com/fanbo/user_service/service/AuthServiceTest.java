package com.fanbo.user_service.service;

import com.fanbo.user_service.Security.JwtUtils;
import com.fanbo.user_service.client.MailServiceClient;
import com.fanbo.user_service.dto.LoginRequest;
import com.fanbo.user_service.dto.RegisterRequest;
import com.fanbo.user_service.dto.ValidateOtpRequest;
import com.fanbo.user_service.entity.User;
import com.fanbo.user_service.event.OtpEventPublisher;
import com.fanbo.user_service.repository.UserRepository;
import feign.FeignException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.assertj.core.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
public class AuthServiceTest {
    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private JwtUtils jwtUtils;
    @Mock
    private OtpEventPublisher eventPublisher;
    @Mock
    private MailServiceClient mailServiceClient;

    @InjectMocks
    private AuthService authService;

    //REGISTER TESTS
    @Test
    public void register_shouldThrowException_whenEmailAlreadyExists() {
        //arrange
        RegisterRequest request = new RegisterRequest("test","testtest","test@gmail.com");
        when(userRepository.existsByEmail(request.getEmail()))
                .thenReturn(true);

        //act and assert
        //metoda juinit assertions mniej czytelne
        //assertThrows(IllegalStateException.class, () -> authService.register(request));
        //AssertJ
        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    public void register_shouldSaveUser_whenEmailIsNew() {
        //arrange
        RegisterRequest request = new RegisterRequest("test","testtest","test@gmail.com");
        when(userRepository.existsByEmail(request.getEmail()))
                .thenReturn(false);

        when(passwordEncoder.encode(request.getPassword())).thenReturn("succes");

        //act
        authService.register(request);

        //assert
        verify(userRepository).save(any(User.class));
    }

    @Test
    public void register_shouldEncodePassword_whenPasswordIsNew() {
        //arrange
        RegisterRequest request = new RegisterRequest("test","testtest","test@gmail.com");
        when(userRepository.existsByEmail(request.getEmail()))
                .thenReturn(false);
        //act
        authService.register(request);

        //assert
        verify(passwordEncoder).encode(request.getPassword());
    }

    //LOGIN TESTS

    @Test
    public void login_shouldThrowException_whenPasswordDoesNotMatch() {
        //arrange
        LoginRequest request = new LoginRequest("test","testtest");
        //tutaj wyjasnienie bo sie wywalilem
        //testowac moja logike a nie framweork tak ja k wcenisj mielame niestety
        //wrzucam dla frameworka cos nie wazne co ale ma wyrzucic bad credentials i esjt git
        when(authenticationManager.authenticate(any()))
                .thenThrow(BadCredentialsException.class);

        //act and assert
        //teraz sprawdzam loginservice czy sie logujac wyrzuci wyjatek z wyzej
        //ktory powinno wyrzicic zawsze
        assertThatThrownBy(() -> authService.login(request));
    }

    @Test
    public void login_shouldPublishOtpEvent_whenEmailAndPasswordMatch() {
        //arrange
        LoginRequest request = new LoginRequest("test","testtest");
        when(userRepository.findByEmail("test")).thenReturn(Optional.of(user(0, null)));

        //act
        //wywoluje loign
        authService.login(request);

        //assert
        //spradzam czy sie odzywa publisher
        verify(eventPublisher).publishOtpEvent(any());
    }

    @Test
    public void login_shouldNotSendNewCode_whenAccountIsLocked() {
        //arrange
        //dobre haslo, ale konto zablokowane - nowy kod pozwolilby obejsc blokade
        when(userRepository.findByEmail("test")).thenReturn(Optional.of(user(0, LocalDateTime.now().plusMinutes(3))));

        //act and assert
        assertThatThrownBy(() -> authService.login(new LoginRequest("test", "testtest")))
                .isInstanceOf(AccountLockedException.class);
        verify(eventPublisher, never()).publishOtpEvent(any());
    }

    //LOGIN VERIFY (OTP) TESTS

    @Test
    public void loginVerify_shouldReturnJwt_andResetFailedAttempts_whenOtpIsValid() {
        //arrange
        User user = user(2, null);
        when(userRepository.findByEmail("test@gmail.com")).thenReturn(Optional.of(user));
        when(jwtUtils.generateJwtToken("test@gmail.com")).thenReturn("jwt-token");

        //act
        String token = authService.loginVerify(new ValidateOtpRequest("test@gmail.com", "123456"));

        //assert
        assertThat(token).isEqualTo("jwt-token");
        assertThat(user.getFailedOtpAttempts()).isZero();
        verify(mailServiceClient).validateOtp(any(ValidateOtpRequest.class));
    }

    @Test
    public void loginVerify_shouldCountFailedAttempt_whenOtpIsWrong() {
        //arrange
        User user = user(0, null);
        when(userRepository.findByEmail("test@gmail.com")).thenReturn(Optional.of(user));
        //feign rzuca BadRequest gdy mail-service odpowie 400 (zly kod)
        doThrow(FeignException.BadRequest.class).when(mailServiceClient).validateOtp(any());

        //act and assert
        assertThatThrownBy(() -> authService.loginVerify(new ValidateOtpRequest("test@gmail.com", "000000")))
                .isInstanceOf(FeignException.BadRequest.class);
        assertThat(user.getFailedOtpAttempts()).isEqualTo(1);
        assertThat(user.getLockedUntil()).isNull();
        verify(userRepository).save(user);
        verify(jwtUtils, never()).generateJwtToken(anyString());
    }

    @Test
    public void loginVerify_shouldLockAccountFor5Minutes_afterThirdWrongCode() {
        //arrange
        User user = user(2, null);
        when(userRepository.findByEmail("test@gmail.com")).thenReturn(Optional.of(user));
        doThrow(FeignException.BadRequest.class).when(mailServiceClient).validateOtp(any());

        //act and assert
        assertThatThrownBy(() -> authService.loginVerify(new ValidateOtpRequest("test@gmail.com", "000000")))
                .isInstanceOf(AccountLockedException.class);
        assertThat(user.getLockedUntil())
                .isBetween(LocalDateTime.now().plusMinutes(4), LocalDateTime.now().plusMinutes(5));
        //licznik od zera - po blokadzie znowu sa 3 proby
        assertThat(user.getFailedOtpAttempts()).isZero();
    }

    @Test
    public void loginVerify_shouldNotEvenCheckCode_whenAccountIsLocked() {
        //arrange
        when(userRepository.findByEmail("test@gmail.com"))
                .thenReturn(Optional.of(user(0, LocalDateTime.now().plusMinutes(3))));

        //act and assert
        //nawet dobry kod nie przejdzie - inaczej dalej daloby sie zgadywac
        assertThatThrownBy(() -> authService.loginVerify(new ValidateOtpRequest("test@gmail.com", "123456")))
                .isInstanceOf(AccountLockedException.class);
        verify(mailServiceClient, never()).validateOtp(any());
        verify(jwtUtils, never()).generateJwtToken(anyString());
    }

    @Test
    public void loginVerify_shouldWorkAgain_whenLockExpired() {
        //arrange
        when(userRepository.findByEmail("test@gmail.com"))
                .thenReturn(Optional.of(user(0, LocalDateTime.now().minusSeconds(1))));
        when(jwtUtils.generateJwtToken("test@gmail.com")).thenReturn("jwt-token");

        //act
        String token = authService.loginVerify(new ValidateOtpRequest("test@gmail.com", "123456"));

        //assert
        assertThat(token).isEqualTo("jwt-token");
    }

    @Test
    public void loginVerify_shouldNotCountAttempt_whenMailServiceIsDown() {
        //arrange
        User user = user(0, null);
        when(userRepository.findByEmail("test@gmail.com")).thenReturn(Optional.of(user));
        //awaria mail-service to nie wina uzytkownika - nie moze go to zablokowac
        doThrow(new RuntimeException("connection refused")).when(mailServiceClient).validateOtp(any());

        //act and assert
        assertThatThrownBy(() -> authService.loginVerify(new ValidateOtpRequest("test@gmail.com", "123456")));
        assertThat(user.getFailedOtpAttempts()).isZero();
        verify(userRepository, never()).save(any());
    }

    @Test
    public void loginVerify_shouldReject_whenUserDoesNotExist() {
        //arrange
        when(userRepository.findByEmail("brak@gmail.com")).thenReturn(Optional.empty());

        //act and assert
        assertThatThrownBy(() -> authService.loginVerify(new ValidateOtpRequest("brak@gmail.com", "123456")))
                .isInstanceOf(BadCredentialsException.class);
        verify(mailServiceClient, never()).validateOtp(any());
    }

    //UNLOCK TESTS

    @Test
    public void verifyPassword_shouldThrowException_whenPasswordDoesNotMatch() {
        //arrange
        when(authenticationManager.authenticate(any()))
                .thenThrow(BadCredentialsException.class);

        //act and assert
        assertThatThrownBy(() -> authService.verifyPassword("test@gmail.com", "zlehaslo"))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    public void verifyPassword_shouldNotSendOtp_whenPasswordMatches() {
        //act
        authService.verifyPassword("test@gmail.com", "testtest");

        //assert
        //odblokowanie ma byc samym haslem - bez nowego maila z kodem
        verify(authenticationManager).authenticate(any(UsernamePasswordAuthenticationToken.class));
        verify(eventPublisher, never()).publishOtpEvent(any());
    }

    private static User user(int failedOtpAttempts, LocalDateTime lockedUntil) {
        return User.builder().name("test").email("test@gmail.com").passwordHash("hash")
                .failedOtpAttempts(failedOtpAttempts).lockedUntil(lockedUntil).build();
    }
}
