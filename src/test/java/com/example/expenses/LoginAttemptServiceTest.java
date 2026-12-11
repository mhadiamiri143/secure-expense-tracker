package com.example.expenses;

import com.example.expenses.model.AuditAction;
import com.example.expenses.model.User;
import com.example.expenses.repository.UserRepository;
import com.example.expenses.security.LoginAttemptService;
import com.example.expenses.service.AuditService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Unit tests with the repository and audit log mocked: no database, no Spring. */
@ExtendWith(MockitoExtension.class)
class LoginAttemptServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-08T12:00:00Z");

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditService auditService;

    private LoginAttemptService service;
    private User alice;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        service = new LoginAttemptService(userRepository, auditService, 5, Duration.ofMinutes(15), clock);
        alice = TestUsers.withId(1L, "alice");
    }

    @Test
    void wrongPasswordIsCountedAndLogged() {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));

        service.loginFailed("  Alice ");

        assertThat(alice.getFailedAttempts()).isEqualTo(1);
        verify(auditService).record(1L, AuditAction.LOGIN_FAILED, "Wrong password (1 of 5)");
    }

    @Test
    void fifthWrongPasswordLocksTheAccountAndLogsIt() {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));

        for (int i = 0; i < 5; i++) {
            service.loginFailed("alice");
        }

        assertThat(alice.isLocked(NOW)).isTrue();
        assertThat(alice.isLocked(NOW.plus(Duration.ofMinutes(15)))).isFalse();
        verify(auditService, times(4)).record(eq(1L), eq(AuditAction.LOGIN_FAILED), anyString());
        verify(auditService).record(1L, AuditAction.ACCOUNT_LOCKED,
                "Locked for 15 minutes after 5 wrong passwords in a row");
    }

    @Test
    void unknownUsernameIsIgnored() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        service.loginFailed("ghost");

        verifyNoInteractions(auditService);
    }

    @Test
    void successfulLoginResetsTheCounterAndIsLogged() {
        alice.recordFailedLogin(5, Duration.ofMinutes(15), NOW);
        alice.recordFailedLogin(5, Duration.ofMinutes(15), NOW);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));

        service.loginSucceeded("alice");

        assertThat(alice.getFailedAttempts()).isZero();
        verify(auditService).record(1L, AuditAction.LOGIN_SUCCEEDED, null);
    }

    @Test
    void successfulLoginOfAnUnknownUsernameIsIgnored() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        service.loginSucceeded("ghost");

        verifyNoInteractions(auditService);
    }
}
