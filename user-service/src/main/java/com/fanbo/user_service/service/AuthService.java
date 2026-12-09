package com.fanbo.user_service.service;

import com.fanbo.user_service.Security.JwtUtils;
import com.fanbo.user_service.client.MailServiceClient;
import com.fanbo.user_service.dto.LoginRequest;
import com.fanbo.user_service.dto.RegisterRequest;
import com.fanbo.user_service.dto.ValidateOtpRequest;
import com.fanbo.user_service.dto.VerifyOtpRequest;
import com.fanbo.user_service.entity.User;
import com.fanbo.user_service.event.OtpEventPublisher;
import com.fanbo.user_service.repository.UserRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AuthService {
    static final int MAX_OTP_ATTEMPTS = 3;
    static final Duration LOCK_TIME = Duration.ofMinutes(5);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtUtils jwtUtils;
    private final OtpEventPublisher eventPublisher;
    private final MailServiceClient mailServiceClient;

    @Transactional
    public void register(RegisterRequest registerRequest) {
        if(userRepository.existsByEmail(registerRequest.getEmail())) {
            throw new IllegalStateException("Email already in use");
        }

        User user = User.builder().name(registerRequest.getName())
                .email(registerRequest.getEmail())
                .passwordHash(passwordEncoder.encode(registerRequest.getPassword()))
                .build();

        userRepository.save(user);
        eventPublisher.publishOtpEvent(user.getEmail());

        //dodac event register ze sie udalo zarejestrowac uzytkownika

    }
    @Transactional
    public String login(LoginRequest loginRequest) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(loginRequest.getEmail(), loginRequest.getPassword())
        );
        //zablokowane konto nie dostaje nowego kodu - inaczej blokade daloby sie obejsc proszac o nowy kod
        checkNotLocked(findUser(loginRequest.getEmail()));
        eventPublisher.publishOtpEvent(loginRequest.getEmail());
        return "Check your Email for OTP code";
//        SecurityContextHolder.getContext().setAuthentication(authentication);
//
//        String jwt = jwtUtils.generateJwtToken(authentication);
//
//        return jwt;
    }
    //odblokowanie zablokowanego sejfu: samo haslo glowne, bez nowego OTP (token JWT juz jest)
    //zle haslo -> authenticate rzuca BadCredentialsException
    public void verifyPassword(String email, String password) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, password)
        );
    }

    //bez @Transactional: licznik blednych prob ma sie zapisac, mimo ze potem rzucamy wyjatek
    public String loginVerify(ValidateOtpRequest validateOtpRequest) {
        User user = findUser(validateOtpRequest.getEmail());
        checkNotLocked(user);

        try {
            mailServiceClient.validateOtp(new ValidateOtpRequest(validateOtpRequest.getEmail(), validateOtpRequest.getCode()));
        } catch (FeignException.BadRequest e) {
            //mail-service odpowiedzial 400 = zly kod. Awaria mail-service (inny wyjatek) to nie wina
            //uzytkownika, wiec jej nie liczymy
            registerFailedAttempt(user);
            checkNotLocked(user); //trzecia bledna proba od razu konczy sie blokada
            throw e;
        }

        user.setFailedOtpAttempts(0);
        user.setLockedUntil(null);
        userRepository.save(user);
        return jwtUtils.generateJwtToken(user.getEmail());
    }

    private void registerFailedAttempt(User user) {
        user.setFailedOtpAttempts(user.getFailedOtpAttempts() + 1);
        if (user.getFailedOtpAttempts() >= MAX_OTP_ATTEMPTS) {
            user.setFailedOtpAttempts(0);
            user.setLockedUntil(LocalDateTime.now().plus(LOCK_TIME));
        }
        userRepository.save(user);
    }

    private void checkNotLocked(User user) {
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(LocalDateTime.now())) {
            throw new AccountLockedException(user.getLockedUntil());
        }
    }

    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new BadCredentialsException("invalid email"));
    }
}
