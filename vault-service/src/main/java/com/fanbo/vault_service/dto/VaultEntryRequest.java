package com.fanbo.vault_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VaultEntryRequest {

    @NotBlank(message = "domain name can't be empty")
    private String domainName;

    @NotBlank(message = "login can't be empty")
    private String login;

    @NotBlank(message = "password can't be empty")
    private String password;

    @Size(max = 10, message = "max 10 tags per entry")
    @Builder.Default
    private List<String> tags = new ArrayList<>();
}
