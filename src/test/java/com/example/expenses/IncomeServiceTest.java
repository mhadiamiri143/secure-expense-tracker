package com.example.expenses;

import com.example.expenses.dto.IncomeForm;
import com.example.expenses.model.AuditAction;
import com.example.expenses.model.Income;
import com.example.expenses.model.User;
import com.example.expenses.repository.IncomeRepository;
import com.example.expenses.repository.UserRepository;
import com.example.expenses.service.AuditService;
import com.example.expenses.service.IncomeService;
import com.example.expenses.service.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IncomeServiceTest {

    private static final Long USER_ID = 1L;
    private static final YearMonth OCTOBER = YearMonth.of(2026, 10);
    private static final LocalDate FIRST = LocalDate.of(2026, 10, 1);
    private static final LocalDate LAST = LocalDate.of(2026, 10, 31);

    @Mock
    private IncomeRepository incomeRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditService auditService;

    private IncomeService service;
    private User alice;

    @BeforeEach
    void setUp() {
        service = new IncomeService(incomeRepository, userRepository, auditService);
        alice = TestUsers.withId(USER_ID, "alice");
    }

    @Test
    void totalForAMonthWithoutIncomeIsZeroCents() {
        when(incomeRepository.totalBetween(USER_ID, FIRST, LAST)).thenReturn(null);

        BigDecimal total = service.totalForMonth(USER_ID, OCTOBER);

        assertThat(total).isEqualByComparingTo("0");
        assertThat(total.scale()).isEqualTo(2);
    }

    @Test
    void totalForAMonthIsRoundedToCents() {
        when(incomeRepository.totalBetween(USER_ID, FIRST, LAST)).thenReturn(new BigDecimal("1234.5"));

        assertThat(service.totalForMonth(USER_ID, OCTOBER)).isEqualTo(new BigDecimal("1234.50"));
    }

    @Test
    void addingIncomeTrimsTheSourceAndLogsIt() {
        when(userRepository.getReferenceById(USER_ID)).thenReturn(alice);
        when(incomeRepository.save(any(Income.class))).then(returnsFirstArg());
        IncomeForm form = new IncomeForm();
        form.setSource("  Salary ");
        form.setAmount(new BigDecimal("25000.00"));
        form.setDate(FIRST);

        service.add(USER_ID, form);

        ArgumentCaptor<Income> saved = ArgumentCaptor.forClass(Income.class);
        verify(incomeRepository).save(saved.capture());
        assertThat(saved.getValue().getSource()).isEqualTo("Salary");
        assertThat(saved.getValue().getAmount()).isEqualByComparingTo("25000.00");
        assertThat(saved.getValue().getOwner()).isSameAs(alice);
        verify(auditService).record(eq(USER_ID), eq(AuditAction.INCOME_ADDED), anyString());
    }

    @Test
    void deletingYourOwnIncomeRemovesItAndLogsIt() {
        Income income = new Income(alice, new BigDecimal("500.00"), "Gift", FIRST);
        when(incomeRepository.findByIdAndOwnerId(9L, USER_ID)).thenReturn(Optional.of(income));

        service.delete(USER_ID, 9L);

        verify(incomeRepository).delete(income);
        verify(auditService).record(eq(USER_ID), eq(AuditAction.INCOME_DELETED), anyString());
    }

    @Test
    void deletingIncomeThatIsNotYoursFailsWithoutTouchingAnything() {
        when(incomeRepository.findByIdAndOwnerId(9L, USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(USER_ID, 9L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Income 9 not found");

        verify(incomeRepository, never()).delete(any(Income.class));
        verifyNoInteractions(auditService);
    }
}
