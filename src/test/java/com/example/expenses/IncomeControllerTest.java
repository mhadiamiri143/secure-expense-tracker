package com.example.expenses;

import com.example.expenses.config.TimeConfig;
import com.example.expenses.dto.IncomeForm;
import com.example.expenses.security.AppUserDetails;
import com.example.expenses.security.SecurityConfig;
import com.example.expenses.service.IncomeService;
import com.example.expenses.web.IncomeController;
import com.example.expenses.web.MoneyFormatter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.YearMonth;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/** The income page, with the income service mocked. */
@WebMvcTest(IncomeController.class)
@Import({TimeConfig.class, SecurityConfig.class, MoneyFormatter.class})
class IncomeControllerTest {

    private static final YearMonth OCTOBER = YearMonth.of(2026, 10);
    private static final AppUserDetails ALICE = new AppUserDetails(1L, "alice", "unused", false);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IncomeService incomeService;

    @BeforeEach
    void emptyMonth() {
        when(incomeService.totalForMonth(anyLong(), any())).thenReturn(BigDecimal.ZERO);
    }

    @Test
    void pageShowsTheRequestedMonth() throws Exception {
        mockMvc.perform(get("/income").param("month", "2026-10").with(user(ALICE)))
                .andExpect(status().isOk())
                .andExpect(view().name("income"))
                .andExpect(model().attribute("month", OCTOBER));
    }

    @Test
    void pageShowsTheCurrentMonthWhenNoneIsGiven() throws Exception {
        mockMvc.perform(get("/income").with(user(ALICE)))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("month", "incomeForm"));
    }

    @Test
    void invalidFormWithoutADateStaysOnThePageAndSavesNothing() throws Exception {
        mockMvc.perform(post("/income").with(csrf()).with(user(ALICE)))
                .andExpect(status().isOk())
                .andExpect(view().name("income"))
                .andExpect(model().attributeHasFieldErrors("incomeForm", "source", "amount", "date"));

        verify(incomeService, never()).add(anyLong(), any(IncomeForm.class));
    }

    @Test
    void invalidFormWithADateShowsThatMonth() throws Exception {
        mockMvc.perform(post("/income").with(csrf()).with(user(ALICE))
                        .param("source", "")
                        .param("amount", "10.00")
                        .param("date", "2026-10-01"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("month", OCTOBER))
                .andExpect(model().attributeHasFieldErrors("incomeForm", "source"));

        verify(incomeService, never()).add(anyLong(), any(IncomeForm.class));
    }

    @Test
    void validFormIsSavedAndRedirectsToThatMonth() throws Exception {
        mockMvc.perform(post("/income").with(csrf()).with(user(ALICE))
                        .param("source", "Salary")
                        .param("amount", "25000.00")
                        .param("date", "2026-10-01"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/income?month=2026-10"))
                .andExpect(flash().attribute("message", "Income added."));

        verify(incomeService).add(anyLong(), any(IncomeForm.class));
    }

    @Test
    void deleteKeepsTheMonthInTheRedirect() throws Exception {
        mockMvc.perform(post("/income/9/delete").param("month", "2026-10").with(csrf()).with(user(ALICE)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/income?month=2026-10"))
                .andExpect(flash().attribute("message", "Income deleted."));

        verify(incomeService).delete(1L, 9L);
    }

    @Test
    void deleteWithoutAMonthRedirectsToThePlainPage() throws Exception {
        mockMvc.perform(post("/income/9/delete").with(csrf()).with(user(ALICE)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/income"));

        verify(incomeService).delete(1L, 9L);
    }
}
