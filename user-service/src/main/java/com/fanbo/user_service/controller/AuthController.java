package com.fanbo.user_service.controller;

import com.fanbo.user_service.dto.LoginRequest;
import com.fanbo.user_service.dto.RegisterRequest;
import com.fanbo.user_service.dto.UnlockRequest;
import com.fanbo.user_service.dto.ValidateOtpRequest;
import com.fanbo.user_service.service.AccountLockedException;
import com.fanbo.user_service.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;

    @PostMapping("/register")
    public ResponseEntity<String> register(@Valid @RequestBody RegisterRequest registerRequest) {
        try{
            authService.register(registerRequest);
            return ResponseEntity.ok("User registered succesfully");
        }catch(IllegalStateException e){
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PostMapping("/login")
    public ResponseEntity<String> login(@Valid @RequestBody LoginRequest loginRequest) {
        try{
            String token = authService.login(loginRequest);
            return ResponseEntity.ok(token);
        }catch(AccountLockedException e){
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(e.getMessage());
        }catch(Exception e){
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("invalid email or password");
        }
    }

    //wymaga waznego JWT (SecurityConfig), email bierzemy z tokenu a nie z body
    @PostMapping("/unlock")
    public ResponseEntity<String> unlock(@Valid @RequestBody UnlockRequest unlockRequest, Authentication authentication) {
        try{
            authService.verifyPassword(authentication.getName(), unlockRequest.getPassword());
            return ResponseEntity.ok("unlocked");
        }catch(AuthenticationException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("invalid password");
        }
    }

    @PostMapping("/login/verify")
    public ResponseEntity<String> loginVerify(@RequestBody ValidateOtpRequest validateOtpRequest) {
        try{
            String token = authService.loginVerify(validateOtpRequest);
            return ResponseEntity.ok(token);
        }catch(AccountLockedException e){
            //3 bledne kody OTP -> konto zablokowane na 5 minut
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(e.getMessage());
        }catch(Exception e){
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("invalid or expired token");
        }
    }
}
