package com.fanbo.vault_service.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

//to co widzi frontend na liscie - bez hasla, haslo idzie osobnym endpointem
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class VaultEntryResponse {

    private Long id;
    private String domainName;
    private String login;
    private List<String> tags;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
