package com.example.expenses;

import com.example.expenses.config.TimeConfig;
import com.example.expenses.security.AppUserDetails;
import com.example.expenses.security.SecurityConfig;
import com.example.expenses.service.UserService;
import com.example.expenses.service.UsernameTakenException;
import com.example.expenses.web.AuthController;
import com.example.expenses.web.MoneyFormatter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/** Login and register pages, with the user service mocked. */
@WebMvcTest(AuthController.class)
@Import({TimeConfig.class, SecurityConfig.class, MoneyFormatter.class})
class AuthControllerTest {

    private static final AppUserDetails ALICE = new AppUserDetails(1L, "alice", "unused", false);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @Test
    void loginPageShowsTheLockoutMinutes() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/login"))
                .andExpect(model().attribute("lockoutMinutes", 15L));
    }

    @Test
    void signedInUserIsSentAwayFromTheLoginPage() throws Exception {
        mockMvc.perform(get("/login").with(user(ALICE)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/expenses"));
    }

    @Test
    void registerPageShowsAnEmptyForm() throws Exception {
        mockMvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/register"))
                .andExpect(model().attributeExists("registrationForm"));
    }

    @Test
    void signedInUserIsSentAwayFromTheRegisterPage() throws Exception {
        mockMvc.perform(get("/register").with(user(ALICE)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/expenses"));
    }

    @Test
    void differentPasswordsAreRejectedAndNothingIsRegistered() throws Exception {
        mockMvc.perform(post("/register").with(csrf())
                        .param("username", "alice")
                        .param("password", "longenough1")
                        .param("confirmPassword", "different123"))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/register"))
                .andExpect(model().attributeHasFieldErrors("registrationForm", "confirmPassword"));

        verify(userService, never()).register(anyString(), anyString());
    }

    @Test
    void aTooShortPasswordIsReportedOnThePasswordField() throws Exception {
        mockMvc.perform(post("/register").with(csrf())
                        .param("username", "alice")
                        .param("password", "short")
                        .param("confirmPassword", "other"))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/register"))
                .andExpect(model().attributeHasFieldErrors("registrationForm", "password"));

        verify(userService, never()).register(anyString(), anyString());
    }

    @Test
    void aTakenUsernameIsReportedOnTheUsernameField() throws Exception {
        when(userService.register("alice", "longenough1")).thenThrow(new UsernameTakenException("alice"));

        mockMvc.perform(post("/register").with(csrf())
                        .param("username", "alice")
                        .param("password", "longenough1")
                        .param("confirmPassword", "longenough1"))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/register"))
                .andExpect(model().attributeHasFieldErrors("registrationForm", "username"));
    }

    @Test
    void successfulRegistrationRedirectsToLoginWithAMessage() throws Exception {
        mockMvc.perform(post("/register").with(csrf())
                        .param("username", "alice")
                        .param("password", "longenough1")
                        .param("confirmPassword", "longenough1"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"))
                .andExpect(flash().attribute("message", "Account created. Sign in to continue."));

        verify(userService).register("alice", "longenough1");
    }
}
