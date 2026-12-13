package com.example.expenses;

import com.example.expenses.dto.ExpenseFilter;
import com.example.expenses.dto.ExpenseForm;
import com.example.expenses.model.Category;
import com.example.expenses.model.Expense;
import com.example.expenses.model.PaymentMethod;
import com.example.expenses.service.CsvImportService;
import com.example.expenses.service.RestoreService;
import com.example.expenses.web.MoneyFormatter;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Plain unit tests for small helper classes: no mocks, no database. */
class SmallClassesTest {

    // ---- ExpenseFilter

    @Test
    void filterWithNothingSetIsEmpty() {
        assertThat(new ExpenseFilter(null, null, null).isEmpty()).isTrue();
        assertThat(new ExpenseFilter(null, null, "   ").isEmpty()).isTrue();
    }

    @Test
    void filterWithAnyOneFieldSetIsNotEmpty() {
        assertThat(new ExpenseFilter(YearMonth.of(2026, 10), null, null).isEmpty()).isFalse();
        assertThat(new ExpenseFilter(null, Category.FOOD, null).isEmpty()).isFalse();
        assertThat(new ExpenseFilter(null, null, "tea").isEmpty()).isFalse();
    }

    @Test
    void filterStripsTheSearchTextAndCutsItAtOneHundredCharacters() {
        assertThat(new ExpenseFilter(null, null, "  tea ").q()).isEqualTo("tea");
        assertThat(new ExpenseFilter(null, null, "a".repeat(101)).q()).hasSize(100);
    }

    @Test
    void filterUrlKeepsEveryFilterAndEncodesTheSearchText() {
        ExpenseFilter filter = new ExpenseFilter(YearMonth.of(2026, 10), Category.FOOD, "a b");

        assertThat(filter.url("/expenses", 2)).isEqualTo("/expenses?month=2026-10&category=FOOD&q=a%20b&page=2");
    }

    @Test
    void filterUrlWithNothingToKeepIsJustThePath() {
        ExpenseFilter filter = new ExpenseFilter(null, null);

        assertThat(filter.url("/expenses")).isEqualTo("/expenses");
        assertThat(filter.url("/expenses", 1)).isEqualTo("/expenses?page=1");
    }

    // ---- ExpenseForm

    @Test
    void formFromAnExpenseCopiesEveryField() {
        Expense expense = new Expense(null, "Coffee", new BigDecimal("50.00"), Category.FOOD,
                LocalDate.of(2026, 10, 8), "morning");
        expense.setPaymentMethod(PaymentMethod.PROMPTPAY);

        ExpenseForm form = ExpenseForm.from(expense);

        assertThat(form.getTitle()).isEqualTo("Coffee");
        assertThat(form.getAmount()).isEqualByComparingTo("50.00");
        assertThat(form.getCategory()).isEqualTo(Category.FOOD);
        assertThat(form.getDate()).isEqualTo(LocalDate.of(2026, 10, 8));
        assertThat(form.getNote()).isEqualTo("morning");
        assertThat(form.getPaymentMethod()).isEqualTo(PaymentMethod.PROMPTPAY);
    }

    // ---- MoneyFormatter

    @Test
    void moneyFormatterExposesItsCurrencySettings() {
        MoneyFormatter formatter = new MoneyFormatter("$", "USD");

        assertThat(formatter.getSymbol()).isEqualTo("$");
        assertThat(formatter.getCode()).isEqualTo("USD");
    }

    @Test
    void moneyFormatterHandlesNullZeroAndNegativeAmounts() {
        MoneyFormatter formatter = new MoneyFormatter("$", "USD");

        assertThat(formatter.format(null)).isEmpty();
        assertThat(formatter.format(BigDecimal.ZERO)).isEqualTo("$0.00");
        assertThat(formatter.format(new BigDecimal("-20"))).isEqualTo("-$20.00");
        assertThat(formatter.format(new BigDecimal("1234.5"))).isEqualTo("$1,234.50");
    }

    // ---- RestoreService.Plan

    private static CsvImportService.Row row(boolean valid) {
        return new CsvImportService.Row(2, new ExpenseForm(), null, valid ? List.of() : List.of("bad row"));
    }

    private static RestoreService.BudgetRow budget(boolean valid) {
        return new RestoreService.BudgetRow(2, Category.FOOD, new BigDecimal("100.00"),
                valid ? List.of() : List.of("bad limit"));
    }

    private static RestoreService.Plan plan(List<CsvImportService.Row> expenses, List<RestoreService.BudgetRow> budgets) {
        return new RestoreService.Plan("backup.zip", expenses, budgets, List.of(), List.of());
    }

    @Test
    void planCountsValidAndInvalidRowsSeparately() {
        RestoreService.Plan plan = plan(
                List.of(row(true), row(true), row(false)),
                List.of(budget(true), budget(false), budget(false), budget(false)));

        assertThat(plan.validExpenses()).isEqualTo(2);
        assertThat(plan.invalidExpenses()).isEqualTo(1);
        assertThat(plan.validBudgets()).isEqualTo(1);
        assertThat(plan.invalidBudgets()).isEqualTo(3);
    }

    @Test
    void planHasSomethingToRestoreOnlyWhenAValidRowExists() {
        assertThat(plan(List.of(), List.of()).hasAnythingToRestore()).isFalse();
        assertThat(plan(List.of(row(false)), List.of(budget(false))).hasAnythingToRestore()).isFalse();
        assertThat(plan(List.of(row(true)), List.of()).hasAnythingToRestore()).isTrue();
        assertThat(plan(List.of(), List.of(budget(true), budget(true))).hasAnythingToRestore()).isTrue();
    }
}
