package com.fanbo.vault_service.enitity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Builder
@Table(name = "vault")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class VaultEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;

    @Column(nullable = false)
    private String userId;

    @Column(nullable = false)
    private String domainName;

    @Column(nullable = false)
    private String login;

    @Column(nullable = false)
    private String password;

    //tagi trzymane w osobnej tabeli vault_tags (entry_id, tag)
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "vault_tags", joinColumns = @JoinColumn(name = "entry_id"))
    @Column(name = "tag", nullable = false, length = 32)
    @Builder.Default
    private Set<String> tags = new HashSet<>();

    private LocalDateTime createdAt;

    //null = wpis nigdy nie byl edytowany
    private LocalDateTime updatedAt;
}
