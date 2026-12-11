package com.example.expenses;

import com.example.expenses.model.AuditAction;
import com.example.expenses.model.AuditEntry;
import com.example.expenses.repository.AuditEntryRepository;
import com.example.expenses.service.AuditService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-08T12:00:00Z");

    @Mock
    private AuditEntryRepository auditEntryRepository;

    private AuditService service;

    @BeforeEach
    void setUp() {
        service = new AuditService(auditEntryRepository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private AuditEntry recorded() {
        ArgumentCaptor<AuditEntry> captor = ArgumentCaptor.forClass(AuditEntry.class);
        verify(auditEntryRepository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void recordSavesAnEntryStampedWithTheClockTime() {
        service.record(1L, AuditAction.EXPENSE_CREATED, "Coffee");

        AuditEntry entry = recorded();
        assertThat(entry.getUserId()).isEqualTo(1L);
        assertThat(entry.getAction()).isEqualTo(AuditAction.EXPENSE_CREATED);
        assertThat(entry.getDetails()).isEqualTo("Coffee");
        assertThat(entry.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void detailsAreAllowedToBeMissing() {
        service.record(1L, AuditAction.LOGIN_SUCCEEDED, null);

        assertThat(recorded().getDetails()).isNull();
    }

    @Test
    void detailsOfExactlyTheMaximumLengthAreKept() {
        String details = "b".repeat(AuditEntry.MAX_DETAILS);

        service.record(1L, AuditAction.EXPENSE_UPDATED, details);

        assertThat(recorded().getDetails()).isEqualTo(details);
    }

    @Test
    void longerDetailsAreCutToTheMaximumLengthEndingInDots() {
        service.record(1L, AuditAction.EXPENSE_UPDATED, "a".repeat(AuditEntry.MAX_DETAILS + 100));

        String details = recorded().getDetails();
        assertThat(details).hasSize(AuditEntry.MAX_DETAILS).endsWith("...").startsWith("aaa");
    }

    @Test
    void findForUserReturnsTheRepositoryPage() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<AuditEntry> page = new PageImpl<>(List.of());
        when(auditEntryRepository.findByUserIdOrderByCreatedAtDescIdDesc(1L, pageable)).thenReturn(page);

        assertThat(service.findForUser(1L, pageable)).isSameAs(page);
    }
}
