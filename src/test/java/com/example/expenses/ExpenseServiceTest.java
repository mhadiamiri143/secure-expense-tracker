package com.example.expenses;

import com.example.expenses.dto.ExpenseForm;
import com.example.expenses.model.AuditAction;
import com.example.expenses.model.Category;
import com.example.expenses.model.Expense;
import com.example.expenses.model.PaymentMethod;
import com.example.expenses.model.User;
import com.example.expenses.repository.ExpenseRepository;
import com.example.expenses.repository.UserRepository;
import com.example.expenses.service.AuditService;
import com.example.expenses.service.ExpenseNotFoundException;
import com.example.expenses.service.ExpenseService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** ExpenseService with its repositories mocked; the audit messages are checked word for word. */
@ExtendWith(MockitoExtension.class)
class ExpenseServiceTest {

    private static final Long USER_ID = 1L;
    private static final LocalDate OCT_8 = LocalDate.of(2026, 10, 8);
    private static final LocalDate OCT_9 = LocalDate.of(2026, 10, 9);
    private static final String ARROW = " → ";

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditService auditService;

    private ExpenseService service;
    private User alice;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-10-08T12:00:00Z"), ZoneOffset.UTC);
        service = new ExpenseService(expenseRepository, userRepository, auditService, clock);
        alice = TestUsers.withId(USER_ID, "alice");
    }

    private Expense coffee(Long id) {
        Expense expense = new Expense(alice, "Coffee", new BigDecimal("50.00"), Category.FOOD, OCT_8, null);
        ReflectionTestUtils.setField(expense, "id", id);
        return expense;
    }

    private void owned(Expense expense) {
        when(expenseRepository.findByIdAndOwnerIdAndDeletedAtIsNull(expense.getId(), USER_ID))
                .thenReturn(Optional.of(expense));
    }

    private ExpenseForm form(String title, String amount, Category category, LocalDate date, String note,
                             PaymentMethod method) {
        ExpenseForm form = new ExpenseForm();
        form.setTitle(title);
        form.setAmount(new BigDecimal(amount));
        form.setCategory(category);
        form.setDate(date);
        form.setNote(note);
        form.setPaymentMethod(method);
        return form;
    }

    @Test
    void createTrimsTheTextSavesAllFieldsAndLogsIt() {
        when(userRepository.getReferenceById(USER_ID)).thenReturn(alice);
        when(expenseRepository.save(any(Expense.class))).then(returnsFirstArg());

        Expense created = service.create(USER_ID,
                form("  Coffee ", "50.00", Category.FOOD, OCT_8, "  nice  ", PaymentMethod.CASH));

        ArgumentCaptor<Expense> saved = ArgumentCaptor.forClass(Expense.class);
        verify(expenseRepository).save(saved.capture());
        assertThat(created).isSameAs(saved.getValue());
        assertThat(created.getOwner()).isSameAs(alice);
        assertThat(created.getTitle()).isEqualTo("Coffee");
        assertThat(created.getNote()).isEqualTo("nice");
        assertThat(created.getPaymentMethod()).isEqualTo(PaymentMethod.CASH);
        assertThat(created.getCategory()).isEqualTo(Category.FOOD);
        assertThat(created.getDate()).isEqualTo(OCT_8);
        verify(auditService).record(USER_ID, AuditAction.EXPENSE_CREATED, "#null Coffee (50.00, Food, 2026-10-08)");
    }

    @Test
    void aBlankNoteIsStoredAsNothing() {
        when(userRepository.getReferenceById(USER_ID)).thenReturn(alice);
        when(expenseRepository.save(any(Expense.class))).then(returnsFirstArg());

        Expense created = service.create(USER_ID, form("Tea", "20.00", Category.FOOD, OCT_8, "   ", null));

        assertThat(created.getNote()).isNull();
    }

    @Test
    void importAllSavesEveryRowAndLogsTheFileName() {
        when(userRepository.getReferenceById(USER_ID)).thenReturn(alice);
        List<ExpenseForm> forms = List.of(
                form("Coffee", "50.00", Category.FOOD, OCT_8, "a", PaymentMethod.CARD),
                form("Bus", "15.00", Category.TRANSPORT, OCT_9, null, null));

        int count = service.importAll(USER_ID, forms, "october.csv");

        assertThat(count).isEqualTo(2);
        ArgumentCaptor<Expense> saved = ArgumentCaptor.forClass(Expense.class);
        verify(expenseRepository, times(2)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(Expense::getTitle).containsExactly("Coffee", "Bus");
        assertThat(saved.getAllValues().get(0).getPaymentMethod()).isEqualTo(PaymentMethod.CARD);
        verify(auditService).record(USER_ID, AuditAction.EXPENSES_IMPORTED, "2 expenses from october.csv");
    }

    @Test
    void importAllWithoutAFileNameSaysACsvFile() {
        service.importAll(USER_ID, List.of(), null);

        verify(auditService).record(USER_ID, AuditAction.EXPENSES_IMPORTED, "0 expenses from a CSV file");
    }

    @Test
    void repeatCopiesTheExpenseToTodayIncludingNoteAndPaymentMethod() {
        Expense original = coffee(7L);
        original.setNote("morning");
        original.setPaymentMethod(PaymentMethod.CARD);
        owned(original);
        when(expenseRepository.save(any(Expense.class))).then(returnsFirstArg());

        Expense copy = service.repeat(USER_ID, 7L, OCT_9);

        assertThat(copy.getDate()).isEqualTo(OCT_9);
        assertThat(copy.getNote()).isEqualTo("morning");
        assertThat(copy.getPaymentMethod()).isEqualTo(PaymentMethod.CARD);
        assertThat(copy.getOwner()).isSameAs(alice);
        verify(auditService).record(USER_ID, AuditAction.EXPENSE_CREATED,
                "#null Coffee (50.00, Food, 2026-10-09), repeated from #7");
    }

    @Test
    void updateLogsEveryFieldThatChangedAndStoresTheNewValues() {
        Expense existing = coffee(5L);
        existing.setRecurringExpenseId(77L);
        owned(existing);

        Expense updated = service.update(USER_ID, 5L,
                form(" Latte ", "60.00", Category.TRANSPORT, OCT_9, "x", PaymentMethod.CASH));

        assertThat(updated).isSameAs(existing);
        assertThat(existing.getTitle()).isEqualTo("Latte");
        assertThat(existing.getAmount()).isEqualByComparingTo("60.00");
        assertThat(existing.getCategory()).isEqualTo(Category.TRANSPORT);
        assertThat(existing.getDate()).isEqualTo(OCT_9);
        assertThat(existing.getNote()).isEqualTo("x");
        assertThat(existing.getPaymentMethod()).isEqualTo(PaymentMethod.CASH);
        assertThat(existing.getRecurringExpenseId()).isNull();
        verify(auditService).record(USER_ID, AuditAction.EXPENSE_UPDATED, "#5 Latte: "
                + "title \"Coffee\"" + ARROW + "\"Latte\"; "
                + "amount 50.00" + ARROW + "60.00; "
                + "category Food" + ARROW + "Transport; "
                + "date 2026-10-08" + ARROW + "2026-10-09; "
                + "note (empty)" + ARROW + "\"x\"; "
                + "paid with (empty)" + ARROW + "Cash");
    }

    @Test
    void updateWithTheSameValuesLogsNothingAndKeepsTheRecurringLink() {
        Expense existing = coffee(5L);
        existing.setRecurringExpenseId(77L);
        owned(existing);

        service.update(USER_ID, 5L, form("Coffee", "50.0", Category.FOOD, OCT_8, null, null));

        verifyNoInteractions(auditService);
        assertThat(existing.getRecurringExpenseId()).isEqualTo(77L);
    }

    @Test
    void updateOfAMissingExpenseFails() {
        when(expenseRepository.findByIdAndOwnerIdAndDeletedAtIsNull(9L, USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(USER_ID, 9L,
                form("Coffee", "50.00", Category.FOOD, OCT_8, null, null)))
                .isInstanceOf(ExpenseNotFoundException.class)
                .hasMessage("Expense 9 not found");

        verify(auditService, never()).record(any(), any(), any());
    }

    @Test
    void formForCopiesTheStoredValuesIntoAForm() {
        Expense existing = coffee(5L);
        existing.setNote("morning");
        existing.setPaymentMethod(PaymentMethod.EWALLET);
        owned(existing);

        ExpenseForm form = service.formFor(USER_ID, 5L);

        assertThat(form.getTitle()).isEqualTo("Coffee");
        assertThat(form.getNote()).isEqualTo("morning");
        assertThat(form.getPaymentMethod()).isEqualTo(PaymentMethod.EWALLET);
    }

    @Test
    void lastCategoryForABlankTitleAsksNobody() {
        assertThat(service.lastCategoryFor(USER_ID, "  ")).isEmpty();
        assertThat(service.lastCategoryFor(USER_ID, null)).isEmpty();

        verifyNoInteractions(expenseRepository);
    }

    @Test
    void lastCategoryForATitleUsesTheTrimmedTitle() {
        when(expenseRepository.findFirstByOwnerIdAndDeletedAtIsNullAndTitleIgnoreCaseOrderByDateDescIdDesc(
                USER_ID, "Coffee")).thenReturn(Optional.of(coffee(5L)));

        assertThat(service.lastCategoryFor(USER_ID, " Coffee ")).contains(Category.FOOD);
    }
}
