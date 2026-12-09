package com.fanbo.vault_service.controller;

import com.fanbo.vault_service.dto.VaultEntryRequest;
import com.fanbo.vault_service.dto.VaultEntryResponse;
import com.fanbo.vault_service.service.VaultService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/vault")
@RequiredArgsConstructor
public class VaultController {
    private final VaultService vaultService;

    @GetMapping("/all")
    public ResponseEntity<List<VaultEntryResponse>> getAllEntries(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        String userId = authentication.getName();
        return ResponseEntity.ok(vaultService.getAllEntriesByUser(userId));
    }

    @GetMapping("/{id}/password")
    public ResponseEntity<String> getVaultPassword(@PathVariable("id") Long id, Authentication authentication){
        try {
            return ResponseEntity.ok(vaultService.getUnencryptedEntryById(id, authentication.getName()));
        } catch (Exception e) {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping("/add")
    public ResponseEntity<String> addNewVaultEntry(@Valid @RequestBody VaultEntryRequest request,
            Authentication authentication) {
        try {
            vaultService.addNewVaultEntry(authentication.getName(), request);
            return ResponseEntity.ok("success");
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Error");
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<String> updateVaultEntry(@PathVariable("id") Long id,
            @Valid @RequestBody VaultEntryRequest request, Authentication authentication) {
        try {
            vaultService.updateEntry(id, authentication.getName(), request);
            return ResponseEntity.ok("success");
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("No entries found");
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Error");
        }
    }

    @DeleteMapping("/delete/{id}")
    public ResponseEntity<String> deleteVaultEntry(@PathVariable("id") Long id, Authentication authentication) {
        try{
            vaultService.deleteEntry(id, authentication.getName());
            return ResponseEntity.ok("success");
        }catch(NoSuchElementException e){
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("No entries found");
        }
    }

}
