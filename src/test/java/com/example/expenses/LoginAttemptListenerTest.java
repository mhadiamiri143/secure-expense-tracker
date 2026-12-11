package com.example.expenses;

import com.example.expenses.security.LoginAttemptListener;
import com.example.expenses.security.LoginAttemptService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@ExtendWith(MockitoExtension.class)
class LoginAttemptListenerTest {

    @Mock
    private LoginAttemptService loginAttemptService;

    private LoginAttemptListener listener;
    private Authentication authentication;

    @BeforeEach
    void setUp() {
        listener = new LoginAttemptListener(loginAttemptService);
        authentication = new UsernamePasswordAuthenticationToken("alice", "some-password");
    }

    @Test
    void failedLoginEventIsForwardedWithTheUsername() {
        listener.onFailure(new AuthenticationFailureBadCredentialsEvent(
                authentication, new BadCredentialsException("Bad credentials")));

        verify(loginAttemptService).loginFailed("alice");
        verifyNoMoreInteractions(loginAttemptService);
    }

    @Test
    void successfulLoginEventIsForwardedWithTheUsername() {
        listener.onSuccess(new AuthenticationSuccessEvent(authentication));

        verify(loginAttemptService).loginSucceeded("alice");
        verifyNoMoreInteractions(loginAttemptService);
    }
}
