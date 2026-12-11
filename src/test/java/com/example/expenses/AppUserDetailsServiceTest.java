package com.example.expenses;

import com.example.expenses.model.User;
import com.example.expenses.repository.UserRepository;
import com.example.expenses.security.AppUserDetails;
import com.example.expenses.security.AppUserDetailsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AppUserDetailsServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-08T12:00:00Z");

    @Mock
    private UserRepository userRepository;

    private AppUserDetailsService service;

    @BeforeEach
    void setUp() {
        service = new AppUserDetailsService(userRepository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void knownUserIsLoadedByNormalizedUsername() {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(TestUsers.withId(1L, "alice")));

        AppUserDetails details = (AppUserDetails) service.loadUserByUsername(" Alice ");

        assertThat(details.getId()).isEqualTo(1L);
        assertThat(details.getUsername()).isEqualTo("alice");
        assertThat(details.getPassword()).isEqualTo("hash");
        assertThat(details.isAccountNonLocked()).isTrue();
    }

    @Test
    void lockedUserIsReportedAsLocked() {
        User alice = TestUsers.withId(1L, "alice");
        alice.recordFailedLogin(1, Duration.ofMinutes(15), NOW);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));

        assertThat(service.loadUserByUsername("alice").isAccountNonLocked()).isFalse();
    }

    @Test
    void unknownUserIsRejectedWithoutSayingWhichPartWasWrong() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loadUserByUsername("ghost"))
                .isInstanceOf(UsernameNotFoundException.class)
                .hasMessage("Unknown user");
    }
}
