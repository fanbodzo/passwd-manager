package com.fanbo.vault_service.service;

import com.fanbo.vault_service.dto.VaultEntryRequest;
import com.fanbo.vault_service.dto.VaultEntryResponse;
import com.fanbo.vault_service.enitity.VaultEntry;
import com.fanbo.vault_service.repository.VaultEntryRepository;
import com.fanbo.vault_service.utils.AesEncryptionUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VaultServiceTest {

    private static final String OWNER = "jan@test.pl";
    private static final String OTHER_USER = "obcy@test.pl";

    @Mock
    private VaultEntryRepository vaultEntryRepository;
    @Mock
    private AesEncryptionUtil aesEncryptionUtil;

    @InjectMocks
    private VaultService vaultService;

    //ADD

    @Test
    void addNewVaultEntry_shouldEncryptPassword_beforeSaving() throws Exception {
        when(aesEncryptionUtil.encrypt("tajne")).thenReturn("iv:szyfr");

        vaultService.addNewVaultEntry(OWNER, request("github.com", "jan", "tajne", List.of()));

        VaultEntry saved = captureSaved();
        assertThat(saved.getUserId()).isEqualTo(OWNER);
        assertThat(saved.getPassword()).isEqualTo("iv:szyfr");
    }

    @Test
    void addNewVaultEntry_shouldSetCreationDate_andLeaveEditDateEmpty() throws Exception {
        LocalDateTime before = LocalDateTime.now();

        vaultService.addNewVaultEntry(OWNER, request("github.com", "jan", "tajne", List.of()));

        VaultEntry saved = captureSaved();
        assertThat(saved.getCreatedAt()).isBetween(before, LocalDateTime.now());
        assertThat(saved.getUpdatedAt()).isNull();
    }

    @Test
    void addNewVaultEntry_shouldTrimDomainAndLogin() throws Exception {
        vaultService.addNewVaultEntry(OWNER, request("  github.com ", " jan  ", "tajne", List.of()));

        VaultEntry saved = captureSaved();
        assertThat(saved.getDomainName()).isEqualTo("github.com");
        assertThat(saved.getLogin()).isEqualTo("jan");
    }

    @Test
    void addNewVaultEntry_shouldNormalizeTags() throws Exception {
        //"#Praca", "praca" i " PRACA " to ten sam tag, spacje w srodku zamieniamy na myslnik, puste wyrzucamy
        List<String> tags = Arrays.asList("#Praca", "praca", " PRACA ", "Open  Source", "", "   ", null);

        vaultService.addNewVaultEntry(OWNER, request("github.com", "jan", "tajne", tags));

        assertThat(captureSaved().getTags()).containsExactlyInAnyOrder("praca", "open-source");
    }

    @Test
    void addNewVaultEntry_shouldKeepAtMost10Tags_andCutLongOnes() throws Exception {
        List<String> tags = new ArrayList<>(IntStream.range(0, 15).mapToObj(i -> "tag" + i).toList());
        tags.addFirst("x".repeat(50));

        vaultService.addNewVaultEntry(OWNER, request("github.com", "jan", "tajne", tags));

        Set<String> saved = captureSaved().getTags();
        assertThat(saved).hasSize(10);
        assertThat(saved).contains("x".repeat(32));
    }

    @Test
    void addNewVaultEntry_shouldWork_whenTagsAreMissing() throws Exception {
        vaultService.addNewVaultEntry(OWNER, request("github.com", "jan", "tajne", null));

        assertThat(captureSaved().getTags()).isEmpty();
    }

    //LIST

    @Test
    void getAllEntriesByUser_shouldSortByDomainIgnoringCase_andSortTags() {
        when(vaultEntryRepository.findByUserId(OWNER)).thenReturn(List.of(
                entry(1L, OWNER, "netflix.com", "rozrywka"),
                entry(2L, OWNER, "Allegro", "zakupy", "bank"),
                entry(3L, OWNER, "github.com")));

        List<VaultEntryResponse> result = vaultService.getAllEntriesByUser(OWNER);

        assertThat(result).extracting(VaultEntryResponse::getDomainName)
                .containsExactly("Allegro", "github.com", "netflix.com");
        assertThat(result.getFirst().getTags()).containsExactly("bank", "zakupy");
    }

    //DECRYPT

    @Test
    void getUnencryptedEntryById_shouldDecrypt_forOwner() throws Exception {
        when(vaultEntryRepository.findByIdAndUserId(1L, OWNER)).thenReturn(Optional.of(entry(1L, OWNER, "github.com")));
        when(aesEncryptionUtil.decrypt("iv:szyfr")).thenReturn("tajne");

        assertThat(vaultService.getUnencryptedEntryById(1L, OWNER)).isEqualTo("tajne");
    }

    @Test
    void getUnencryptedEntryById_shouldThrow_forOtherUser() throws Exception {
        //cudzy wpis wyglada jak nieistniejacy - repozytorium szuka po id I uzytkowniku
        when(vaultEntryRepository.findByIdAndUserId(1L, OTHER_USER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> vaultService.getUnencryptedEntryById(1L, OTHER_USER))
                .isInstanceOf(NoSuchElementException.class);
        verify(aesEncryptionUtil, never()).decrypt(anyString());
    }

    //DELETE

    @Test
    void deleteEntry_shouldDelete_forOwner() {
        VaultEntry entry = entry(1L, OWNER, "github.com");
        when(vaultEntryRepository.findByIdAndUserId(1L, OWNER)).thenReturn(Optional.of(entry));

        vaultService.deleteEntry(1L, OWNER);

        verify(vaultEntryRepository).delete(entry);
    }

    @Test
    void deleteEntry_shouldNotDelete_forOtherUser() {
        when(vaultEntryRepository.findByIdAndUserId(1L, OTHER_USER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> vaultService.deleteEntry(1L, OTHER_USER))
                .isInstanceOf(NoSuchElementException.class);
        verify(vaultEntryRepository, never()).delete(any());
    }

    //UPDATE

    @Test
    void updateEntry_shouldReplaceFields_tagsAndReencryptPassword() throws Exception {
        VaultEntry entry = entry(1L, OWNER, "github.com", "stary-tag");
        when(vaultEntryRepository.findByIdAndUserId(1L, OWNER)).thenReturn(Optional.of(entry));
        when(aesEncryptionUtil.encrypt("nowe-haslo")).thenReturn("iv:nowy-szyfr");

        vaultService.updateEntry(1L, OWNER, request("gitlab.com", "jan2", "nowe-haslo", List.of("Dev")));

        VaultEntry saved = captureSaved();
        assertThat(saved.getDomainName()).isEqualTo("gitlab.com");
        assertThat(saved.getLogin()).isEqualTo("jan2");
        assertThat(saved.getPassword()).isEqualTo("iv:nowy-szyfr");
        assertThat(saved.getTags()).containsExactly("dev");
    }

    @Test
    void updateEntry_shouldSetEditDate_andKeepCreationDate() throws Exception {
        LocalDateTime created = LocalDateTime.of(2026, 1, 10, 12, 0);
        VaultEntry entry = entry(1L, OWNER, "github.com");
        entry.setCreatedAt(created);
        when(vaultEntryRepository.findByIdAndUserId(1L, OWNER)).thenReturn(Optional.of(entry));
        LocalDateTime before = LocalDateTime.now();

        vaultService.updateEntry(1L, OWNER, request("github.com", "jan", "nowe", List.of()));

        VaultEntry saved = captureSaved();
        assertThat(saved.getCreatedAt()).isEqualTo(created);
        assertThat(saved.getUpdatedAt()).isBetween(before, LocalDateTime.now());
    }

    @Test
    void getAllEntriesByUser_shouldReturnCreationAndEditDates() {
        VaultEntry entry = entry(1L, OWNER, "github.com");
        entry.setCreatedAt(LocalDateTime.of(2026, 1, 10, 12, 0));
        entry.setUpdatedAt(LocalDateTime.of(2026, 2, 1, 9, 30));
        when(vaultEntryRepository.findByUserId(OWNER)).thenReturn(List.of(entry));

        VaultEntryResponse response = vaultService.getAllEntriesByUser(OWNER).getFirst();

        assertThat(response.getCreatedAt()).isEqualTo(LocalDateTime.of(2026, 1, 10, 12, 0));
        assertThat(response.getUpdatedAt()).isEqualTo(LocalDateTime.of(2026, 2, 1, 9, 30));
    }

    @Test
    void updateEntry_shouldThrow_forOtherUser() {
        when(vaultEntryRepository.findByIdAndUserId(1L, OTHER_USER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> vaultService.updateEntry(1L, OTHER_USER, request("x", "x", "x", List.of())))
                .isInstanceOf(NoSuchElementException.class);
        verify(vaultEntryRepository, never()).save(any());
    }

    //POMOCNICZE

    private VaultEntry captureSaved() {
        ArgumentCaptor<VaultEntry> captor = ArgumentCaptor.forClass(VaultEntry.class);
        verify(vaultEntryRepository).save(captor.capture());
        return captor.getValue();
    }

    private static VaultEntryRequest request(String domain, String login, String password, List<String> tags) {
        return VaultEntryRequest.builder().domainName(domain).login(login).password(password).tags(tags).build();
    }

    private static VaultEntry entry(Long id, String userId, String domain, String... tags) {
        return VaultEntry.builder().id(id).userId(userId).domainName(domain).login("jan")
                .password("iv:szyfr").tags(new HashSet<>(Set.of(tags))).build();
    }
}
