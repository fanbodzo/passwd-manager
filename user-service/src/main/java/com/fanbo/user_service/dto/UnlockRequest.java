package com.fanbo.user_service.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

//odblokowanie sejfu - email bierzemy z tokenu JWT, wiec wystarczy samo haslo
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UnlockRequest {

    @NotBlank(message = "password is required")
    private String password;
}
