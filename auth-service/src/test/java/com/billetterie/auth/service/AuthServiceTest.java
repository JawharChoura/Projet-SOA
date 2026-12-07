package com.billetterie.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.billetterie.auth.api.dto.LoginRequest;
import com.billetterie.auth.api.dto.CreatePartnerRequest;
import com.billetterie.auth.api.dto.RegisterRequest;
import com.billetterie.auth.model.AuthUser;
import com.billetterie.auth.repository.AuthUserRepository;
import com.billetterie.auth.security.JwtTokenService;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

class AuthServiceTest {

    @Mock
    private AuthUserRepository users;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtTokenService tokens;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        authService = new AuthService(users, passwordEncoder, tokens);
    }

    @Test
    void registerNormalizesEmailHashesPasswordAndAssignsTravelerRole() {
        when(users.existsByEmail("user@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("bcrypt-hash");
        when(users.saveAndFlush(any(AuthUser.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(tokens.issue(any(AuthUser.class))).thenReturn("signed-jwt");
        when(tokens.getExpirationSeconds()).thenReturn(86400L);

        var response = authService.register(new RegisterRequest(
                " User@Example.com ",
                "password123",
                "Ben Ali",
                "Ahmed",
                "+21612345678"));

        ArgumentCaptor<AuthUser> savedUser = ArgumentCaptor.forClass(AuthUser.class);
        verify(users).saveAndFlush(savedUser.capture());
        assertThat(savedUser.getValue().getEmail()).isEqualTo("user@example.com");
        assertThat(savedUser.getValue().getPasswordHash()).isEqualTo("bcrypt-hash");
        assertThat(savedUser.getValue().getRoles()).extracting(Enum::name).containsExactly("TRAVELER");
        assertThat(response.token()).isEqualTo("signed-jwt");
        assertThat(response.user().email()).isEqualTo("user@example.com");
    }

    @Test
    void registerReturnsConflictWhenEmailAlreadyExists() {
        when(users.existsByEmail("user@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(new RegisterRequest(
                "user@example.com",
                "password123",
                "Ben Ali",
                "Ahmed",
                null)))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void registerRejectsPasswordsThatWouldBeTruncatedByBcrypt() {
        String password = "é".repeat(37);

        assertThatThrownBy(() -> authService.register(new RegisterRequest(
                "user@example.com",
                password,
                "Ben Ali",
                "Ahmed",
                null)))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void loginUsesSameGenericErrorForUnknownEmailOrWrongPassword() {
        when(users.findByEmail("user@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("user@example.com", "wrong-pass")))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void adminCreatedPartnerReceivesOnlyPartnerRoleAndPartnerCode() {
        when(users.existsByEmail("partner@example.com")).thenReturn(false);
        when(users.existsByPartnerCode("PARTNER-01")).thenReturn(false);
        when(passwordEncoder.encode("partner-password-123")).thenReturn("bcrypt-hash");
        when(users.saveAndFlush(any(AuthUser.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = authService.createPartner(new CreatePartnerRequest(
                " Partner@Example.com ",
                "partner-password-123",
                "Ben Ali",
                "Ahmed",
                "PARTNER-01"));

        ArgumentCaptor<AuthUser> savedUser = ArgumentCaptor.forClass(AuthUser.class);
        verify(users).saveAndFlush(savedUser.capture());
        assertThat(savedUser.getValue().getRoles()).extracting(Enum::name).containsExactly("PARTNER");
        assertThat(savedUser.getValue().getPartnerCode()).isEqualTo("PARTNER-01");
        assertThat(response.partnerCode()).isEqualTo("PARTNER-01");
    }

    @Test
    void partnerCodeMustBeUnique() {
        when(users.existsByEmail("partner@example.com")).thenReturn(false);
        when(users.existsByPartnerCode("PARTNER-01")).thenReturn(true);

        assertThatThrownBy(() -> authService.createPartner(new CreatePartnerRequest(
                "partner@example.com",
                "partner-password-123",
                "Ben Ali",
                "Ahmed",
                "PARTNER-01")))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
    }
}
