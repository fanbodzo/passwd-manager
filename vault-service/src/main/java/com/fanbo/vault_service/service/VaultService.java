package com.fanbo.vault_service.service;

import com.fanbo.vault_service.dto.VaultEntryRequest;
import com.fanbo.vault_service.dto.VaultEntryResponse;
import com.fanbo.vault_service.enitity.VaultEntry;
import com.fanbo.vault_service.repository.VaultEntryRepository;
import com.fanbo.vault_service.utils.AesEncryptionUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class VaultService {

    private static final int MAX_TAGS = 10;
    private static final int MAX_TAG_LENGTH = 32;

    private final VaultEntryRepository vaultEntryRepository;
    private final AesEncryptionUtil aesEncryptionUtil;

    public List<VaultEntryResponse> getAllEntriesByUser(String userId) {
        return vaultEntryRepository.findByUserId(userId).stream()
                .sorted(Comparator.comparing(VaultEntry::getDomainName, String.CASE_INSENSITIVE_ORDER))
                .map(this::toResponse)
                .toList();
    }

    public Optional<VaultEntry> getEntryByDomainName(String domainName){
        return vaultEntryRepository.findByDomainName(domainName);
    }

    public void addNewVaultEntry(String userId,VaultEntryRequest request) throws Exception {
        VaultEntry vaultEntry = VaultEntry.builder().userId(userId)
                .domainName(request.getDomainName().trim())
                .login(request.getLogin().trim())
                .password(aesEncryptionUtil.encrypt(request.getPassword()))
                .tags(normalizeTags(request.getTags()))
                .createdAt(LocalDateTime.now())
                .build();

        vaultEntryRepository.save(vaultEntry);
    }

    public void updateEntry(Long id, String userId, VaultEntryRequest request) throws Exception {
        VaultEntry vaultEntry = findOwnedEntry(id, userId);

        vaultEntry.setDomainName(request.getDomainName().trim());
        vaultEntry.setLogin(request.getLogin().trim());
        vaultEntry.setPassword(aesEncryptionUtil.encrypt(request.getPassword()));
        vaultEntry.getTags().clear();
        vaultEntry.getTags().addAll(normalizeTags(request.getTags()));
        vaultEntry.setUpdatedAt(LocalDateTime.now());

        vaultEntryRepository.save(vaultEntry);
    }

    public void deleteEntry(Long id, String userId){
        vaultEntryRepository.delete(findOwnedEntry(id, userId));
    }

    public String getUnencryptedEntryById(Long id, String userId) throws Exception{
        return aesEncryptionUtil.decrypt(findOwnedEntry(id, userId).getPassword());
    }

    //wpis cudzego uzytkownika traktujemy jak nieistniejacy, zeby nie zdradzac ze takie id jest w bazie
    private VaultEntry findOwnedEntry(Long id, String userId) {
        return vaultEntryRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new NoSuchElementException("Entry not found"));
    }

    //"#Praca ", "praca" i "PRACA" to ten sam tag -> "praca"
    private Set<String> normalizeTags(List<String> tags) {
        Set<String> result = new LinkedHashSet<>();
        if (tags == null) {
            return result;
        }
        for (String tag : tags) {
            if (tag == null) continue;
            String normalized = tag.trim().replaceFirst("^#+", "").toLowerCase(Locale.ROOT).replaceAll("\\s+", "-");
            if (normalized.isEmpty()) continue;
            if (normalized.length() > MAX_TAG_LENGTH) {
                normalized = normalized.substring(0, MAX_TAG_LENGTH);
            }
            result.add(normalized);
            if (result.size() == MAX_TAGS) break;
        }
        return result;
    }

    private VaultEntryResponse toResponse(VaultEntry entry) {
        return VaultEntryResponse.builder()
                .id(entry.getId())
                .domainName(entry.getDomainName())
                .login(entry.getLogin())
                .tags(entry.getTags().stream().sorted().toList())
                .createdAt(entry.getCreatedAt())
                .updatedAt(entry.getUpdatedAt())
                .build();
    }
}
