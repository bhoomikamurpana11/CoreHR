package com.vinny.coreHr.service;

import com.vinny.coreHr.dto.ChangePasswordRequest;
import com.vinny.coreHr.dto.CompanyLoginDTO;
import com.vinny.coreHr.dto.SignInRequest;
import com.vinny.coreHr.model.CompanyAccount;
import com.vinny.coreHr.repository.AuthRepository;
import com.vinny.coreHr.security.CompanyPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AuthServiceTest {
    private AuthRepository repository;
    private EmailService email;
    private PasswordEncoder encoder;
    private AuthService service;
    private final String current = "initial-test-password";
    private final String next = "new-secure-password";

    @BeforeEach
    void setUp() {
        repository = mock(AuthRepository.class);
        email = mock(EmailService.class);
        encoder = new BCryptPasswordEncoder(4); // cheap only in tests
        service = new AuthService(repository, email, encoder);
    }

    @Test
    void registrationEmailsRawPasswordButStoresOnlyHash() {
        CompanyLoginDTO dto = new CompanyLoginDTO();
        dto.setName("Acme");
        dto.setEmail("hr@acme.example");
        when(repository.findByEmail(anyString())).thenReturn(Optional.empty());
        when(repository.findByCompanyName(anyString())).thenReturn(Optional.empty());

        service.registerRequest(dto);

        ArgumentCaptor<String> stored = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> mailed = ArgumentCaptor.forClass(String.class);
        verify(repository).registerRequest(eq("Acme"), eq("hr@acme.example"), stored.capture());
        verify(email).sendRegistrationMail(eq("hr@acme.example"), eq("Acme"), mailed.capture());
        assertNotEquals(mailed.getValue(), stored.getValue());
        assertTrue(encoder.matches(mailed.getValue(), stored.getValue()));
    }

    @Test
    void loginRejectsWrongPasswordAndReturnsCompanyOnlyAfterVerification() {
        CompanyAccount account = new CompanyAccount(7, "Acme", "hr@acme.example",
                encoder.encode(current), true, 0);
        when(repository.findByCompanyName("Acme")).thenReturn(Optional.of(account));
        assertThrows(BadCredentialsException.class,
                () -> service.authenticate(new SignInRequest("Acme", "wrong")));
        assertEquals(7, service.authenticate(new SignInRequest("Acme", current)).id());
    }

    @Test
    void changePasswordUsesAuthenticatedIdAndRejectsStaleSessions() {
        String oldHash = encoder.encode(current);
        CompanyAccount before = new CompanyAccount(7, "Acme", "hr@acme.example", oldHash, true, 0);
        CompanyAccount after = new CompanyAccount(7, "Acme", "hr@acme.example", encoder.encode(next), false, 1);
        when(repository.findById(7)).thenReturn(Optional.of(before), Optional.of(after));
        when(repository.updatePassword(eq(7), eq(0L), anyString())).thenReturn(1);

        CompanyAccount changed = service.changePassword(new CompanyPrincipal(7, 0),
                new ChangePasswordRequest(current, next));

        ArgumentCaptor<String> hash = ArgumentCaptor.forClass(String.class);
        verify(repository).updatePassword(eq(7), eq(0L), hash.capture());
        assertTrue(encoder.matches(next, hash.getValue()));
        verify(repository, never()).updatePassword(eq(9), anyLong(), anyString());
        assertFalse(changed.passwordChangeRecommended());
        assertThrows(BadCredentialsException.class, () -> service.currentAccount(new CompanyPrincipal(7, 0)));
    }

    @Test
    void unauthenticatedOrWrongCurrentPasswordCannotUpdate() {
        CompanyAccount account = new CompanyAccount(7, "Acme", "hr@acme.example", encoder.encode(current), true, 0);
        when(repository.findById(7)).thenReturn(Optional.of(account));
        assertThrows(BadCredentialsException.class,
                () -> service.changePassword(null, new ChangePasswordRequest(current, next)));
        assertThrows(IllegalArgumentException.class,
                () -> service.changePassword(new CompanyPrincipal(7, 0), new ChangePasswordRequest("wrong", next)));
        verify(repository, never()).updatePassword(anyInt(), anyLong(), anyString());
    }
}
