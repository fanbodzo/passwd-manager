package com.fanbo.user_service.Security;

import com.fanbo.user_service.entity.User;
import com.fanbo.user_service.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserDetailsServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserDetailsServiceImpl userDetailsService;

    @Test
    void loadUserByUsername_shouldUseEmailAndPasswordHash() {
        User user = User.builder().name("Jan").email("jan@test.pl").passwordHash("$2a$10$hash").build();
        when(userRepository.findByEmail("jan@test.pl")).thenReturn(Optional.of(user));

        UserDetails details = userDetailsService.loadUserByUsername("jan@test.pl");

        assertThat(details.getUsername()).isEqualTo("jan@test.pl");
        assertThat(details.getPassword()).isEqualTo("$2a$10$hash");
    }

    @Test
    void loadUserByUsername_shouldThrow_whenUserDoesNotExist() {
        when(userRepository.findByEmail("brak@test.pl")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userDetailsService.loadUserByUsername("brak@test.pl"))
                .isInstanceOf(UsernameNotFoundException.class);
    }
}
