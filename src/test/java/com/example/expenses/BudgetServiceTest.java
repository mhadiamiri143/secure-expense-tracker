package com.example.expenses;

import com.example.expenses.model.AuditAction;
import com.example.expenses.model.Budget;
import com.example.expenses.model.Category;
import com.example.expenses.model.User;
import com.example.expenses.repository.BudgetRepository;
import com.example.expenses.repository.UserRepository;
import com.example.expenses.service.AuditService;
import com.example.expenses.service.BudgetService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BudgetServiceTest {

    private static final Long USER_ID = 1L;

    @Mock
    private BudgetRepository budgetRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditService auditService;

    private BudgetService service;
    private User alice;

    @BeforeEach
    void setUp() {
        service = new BudgetService(budgetRepository, userRepository, auditService);
        alice = TestUsers.withId(USER_ID, "alice");
    }

    @Test
    void findAllReturnsTheRepositoryResult() {
        List<Budget> budgets = List.of(new Budget(alice, Category.FOOD, new BigDecimal("3000.00")));
        when(budgetRepository.findAllByOwnerIdOrderByCategoryAsc(USER_ID)).thenReturn(budgets);

        assertThat(service.findAll(USER_ID)).isSameAs(budgets);
    }

    @Test
    void settingALimitForANewCategoryCreatesABudget() {
        when(budgetRepository.findByOwnerIdAndCategory(USER_ID, Category.FOOD)).thenReturn(Optional.empty());
        when(userRepository.getReferenceById(USER_ID)).thenReturn(alice);

        service.setLimit(USER_ID, Category.FOOD, new BigDecimal("3000.00"));

        ArgumentCaptor<Budget> saved = ArgumentCaptor.forClass(Budget.class);
        verify(budgetRepository).save(saved.capture());
        assertThat(saved.getValue().getCategory()).isEqualTo(Category.FOOD);
        assertThat(saved.getValue().getMonthlyLimit()).isEqualByComparingTo("3000.00");
        assertThat(saved.getValue().getOwner()).isSameAs(alice);
        verify(auditService).record(USER_ID, AuditAction.BUDGET_SET, "Food: 3000.00");
    }

    @Test
    void settingALimitForAnExistingCategoryUpdatesItInsteadOfCreatingAnother() {
        Budget existing = new Budget(alice, Category.FOOD, new BigDecimal("2000.00"));
        when(budgetRepository.findByOwnerIdAndCategory(USER_ID, Category.FOOD)).thenReturn(Optional.of(existing));

        service.setLimit(USER_ID, Category.FOOD, new BigDecimal("3000.00"));

        assertThat(existing.getMonthlyLimit()).isEqualByComparingTo("3000.00");
        verify(budgetRepository, never()).save(any(Budget.class));
        verify(auditService).record(eq(USER_ID), eq(AuditAction.BUDGET_SET), anyString());
    }

    @Test
    void removingABudgetDeletesItAndLogsTheOldLimit() {
        Budget existing = new Budget(alice, Category.RENT, new BigDecimal("8000.00"));
        when(budgetRepository.findByOwnerIdAndCategory(USER_ID, Category.RENT)).thenReturn(Optional.of(existing));

        service.remove(USER_ID, Category.RENT);

        verify(budgetRepository).delete(existing);
        verify(auditService).record(USER_ID, AuditAction.BUDGET_REMOVED, "Rent: 8000.00");
    }

    @Test
    void removingABudgetThatDoesNotExistDoesNothing() {
        when(budgetRepository.findByOwnerIdAndCategory(USER_ID, Category.FUN)).thenReturn(Optional.empty());

        service.remove(USER_ID, Category.FUN);

        verify(budgetRepository, never()).delete(any(Budget.class));
        verifyNoInteractions(auditService);
    }
}
