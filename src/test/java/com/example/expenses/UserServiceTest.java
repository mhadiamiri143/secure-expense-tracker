package com.example.expenses;

import com.example.expenses.model.AuditAction;
import com.example.expenses.model.User;
import com.example.expenses.repository.UserRepository;
import com.example.expenses.service.AuditService;
import com.example.expenses.service.UserService;
import com.example.expenses.service.UsernameTakenException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuditService auditService;

    private UserService service;

    @BeforeEach
    void setUp() {
        service = new UserService(userRepository, passwordEncoder, auditService);
    }

    @Test
    void registerStoresTheLowercaseUsernameAndTheEncodedPassword() {
        when(userRepository.existsByUsername("alice")).thenReturn(false);
        when(passwordEncoder.encode("plain-text-pw")).thenReturn("encoded-pw");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            ReflectionTestUtils.setField(user, "id", 7L);
            return user;
        });

        User user = service.register("  Alice ", "plain-text-pw");

        assertThat(user.getUsername()).isEqualTo("alice");
        assertThat(user.getPasswordHash()).isEqualTo("encoded-pw").isNotEqualTo("plain-text-pw");
        verify(auditService).record(7L, AuditAction.REGISTERED, "Username alice");
    }

    @Test
    void registeringATakenUsernameFailsBeforeAnythingIsSaved() {
        when(userRepository.existsByUsername("alice")).thenReturn(true);

        assertThatThrownBy(() -> service.register("Alice", "plain-text-pw"))
                .isInstanceOf(UsernameTakenException.class)
                .hasMessageContaining("alice");

        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(passwordEncoder, auditService);
    }
}
