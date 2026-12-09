package com.fanbo.user_service.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Builder
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    private LocalDateTime createdAt = LocalDateTime.now();

    //ochrona przed zgadywaniem kodu OTP: 3 bledne kody = konto zablokowane na 5 minut
    //(default 0, zeby Hibernate mogl dodac kolumne do tabeli, w ktorej juz sa uzytkownicy)
    @Column(nullable = false, columnDefinition = "integer default 0")
    private int failedOtpAttempts;

    private LocalDateTime lockedUntil;

}
