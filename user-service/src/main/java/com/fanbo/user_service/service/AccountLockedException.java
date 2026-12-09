package com.fanbo.user_service.service;

import lombok.Getter;

import java.time.LocalDateTime;

//konto zablokowane po 3 blednych kodach OTP - kontroler zamienia to na 429 Too Many Requests
@Getter
public class AccountLockedException extends RuntimeException {
    private final LocalDateTime lockedUntil;

    public AccountLockedException(LocalDateTime lockedUntil) {
        super("account locked until " + lockedUntil);
        this.lockedUntil = lockedUntil;
    }
}
