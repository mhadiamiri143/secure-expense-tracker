package com.example.expenses;

import com.example.expenses.dto.GoalForm;
import com.example.expenses.model.AuditAction;
import com.example.expenses.model.SavingsGoal;
import com.example.expenses.model.User;
import com.example.expenses.repository.SavingsGoalRepository;
import com.example.expenses.repository.UserRepository;
import com.example.expenses.service.AuditService;
import com.example.expenses.service.NotFoundException;
import com.example.expenses.service.SavingsGoalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SavingsGoalServiceTest {

    private static final Long USER_ID = 1L;
    private static final Long GOAL_ID = 5L;

    @Mock
    private SavingsGoalRepository goalRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditService auditService;

    private SavingsGoalService service;
    private User alice;

    @BeforeEach
    void setUp() {
        service = new SavingsGoalService(goalRepository, userRepository, auditService);
        alice = TestUsers.withId(USER_ID, "alice");
    }

    private SavingsGoal laptopGoal() {
        return new SavingsGoal(alice, "Laptop", new BigDecimal("1000.00"), new BigDecimal("100.00"), null);
    }

    private void goalExists(SavingsGoal goal) {
        when(goalRepository.findByIdAndOwnerId(GOAL_ID, USER_ID)).thenReturn(Optional.of(goal));
    }

    @Test
    void createWithoutAlreadySavedStartsAtZero() {
        when(userRepository.getReferenceById(USER_ID)).thenReturn(alice);
        when(goalRepository.save(any(SavingsGoal.class))).then(returnsFirstArg());
        GoalForm form = new GoalForm();
        form.setName("  Laptop ");
        form.setTargetAmount(new BigDecimal("30000.00"));

        SavingsGoal goal = service.create(USER_ID, form);

        assertThat(goal.getName()).isEqualTo("Laptop");
        assertThat(goal.getSavedAmount()).isEqualByComparingTo("0");
        verify(auditService).record(USER_ID, AuditAction.GOAL_CREATED, "Laptop: target 30000.00");
    }

    @Test
    void createKeepsTheAmountAlreadySaved() {
        when(userRepository.getReferenceById(USER_ID)).thenReturn(alice);
        when(goalRepository.save(any(SavingsGoal.class))).then(returnsFirstArg());
        GoalForm form = new GoalForm();
        form.setName("Trip");
        form.setTargetAmount(new BigDecimal("5000.00"));
        form.setAlreadySaved(new BigDecimal("750.00"));

        SavingsGoal goal = service.create(USER_ID, form);

        assertThat(goal.getSavedAmount()).isEqualByComparingTo("750.00");
    }

    @Test
    void depositAddsToTheSavedAmountAndLogsIt() {
        SavingsGoal goal = laptopGoal();
        goalExists(goal);

        service.deposit(USER_ID, GOAL_ID, new BigDecimal("50.00"));

        assertThat(goal.getSavedAmount()).isEqualByComparingTo("150.00");
        verify(auditService).record(USER_ID, AuditAction.GOAL_DEPOSIT, "Laptop: 50.00, now 150.00 of 1000.00");
    }

    @Test
    void withdrawTakesMoneyOutAndLogsIt() {
        SavingsGoal goal = laptopGoal();
        goalExists(goal);

        service.withdraw(USER_ID, GOAL_ID, new BigDecimal("40.00"));

        assertThat(goal.getSavedAmount()).isEqualByComparingTo("60.00");
        verify(auditService).record(USER_ID, AuditAction.GOAL_WITHDRAWAL, "Laptop: 40.00, now 60.00 of 1000.00");
    }

    @Test
    void withdrawingMoreThanSavedIsRejectedAndNotLogged() {
        SavingsGoal goal = laptopGoal();
        goalExists(goal);

        assertThatThrownBy(() -> service.withdraw(USER_ID, GOAL_ID, new BigDecimal("100.01")))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(goal.getSavedAmount()).isEqualByComparingTo("100.00");
        verifyNoInteractions(auditService);
    }

    @Test
    void withdrawingExactlyWhatIsSavedEmptiesTheGoal() {
        SavingsGoal goal = laptopGoal();
        goalExists(goal);

        service.withdraw(USER_ID, GOAL_ID, new BigDecimal("100.00"));

        assertThat(goal.getSavedAmount()).isEqualByComparingTo("0");
    }

    @Test
    void depositToAGoalThatIsNotYoursFails() {
        when(goalRepository.findByIdAndOwnerId(GOAL_ID, USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deposit(USER_ID, GOAL_ID, new BigDecimal("10.00")))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Savings goal 5 not found");

        verifyNoInteractions(auditService);
    }

    @Test
    void deleteRemovesTheGoalAndLogsWhatWasSaved() {
        SavingsGoal goal = laptopGoal();
        goalExists(goal);

        service.delete(USER_ID, GOAL_ID);

        verify(goalRepository).delete(goal);
        verify(auditService).record(USER_ID, AuditAction.GOAL_DELETED, "Laptop (100.00 saved)");
    }

    @Test
    void deleteOfAGoalThatIsNotYoursDeletesNothing() {
        when(goalRepository.findByIdAndOwnerId(GOAL_ID, USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(USER_ID, GOAL_ID)).isInstanceOf(NotFoundException.class);

        verify(goalRepository, never()).delete(any(SavingsGoal.class));
    }
}
