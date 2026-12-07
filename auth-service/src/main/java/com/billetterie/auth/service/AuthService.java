package com.billetterie.auth.service;

import com.billetterie.auth.api.dto.AuthResponse;
import com.billetterie.auth.api.dto.CreatePartnerRequest;
import com.billetterie.auth.api.dto.LoginRequest;
import com.billetterie.auth.api.dto.PartnerAccountResponse;
import com.billetterie.auth.api.dto.RegisterRequest;
import com.billetterie.auth.api.dto.UserInfo;
import com.billetterie.auth.model.AuthUser;
import com.billetterie.auth.model.UserRole;
import com.billetterie.auth.repository.AuthUserRepository;
import com.billetterie.auth.security.JwtTokenService;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    private final AuthUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService tokens;

    public AuthService(
            AuthUserRepository users,
            PasswordEncoder passwordEncoder,
            JwtTokenService tokens) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        validateBcryptPasswordLength(request.password(), HttpStatus.BAD_REQUEST);
        String email = normalizeEmail(request.email());
        if (users.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email déjà utilisé");
        }

        AuthUser user = new AuthUser(
                email,
                passwordEncoder.encode(request.password()),
                request.nom().trim(),
                request.prenom().trim(),
                normalizeTelephone(request.telephone()));
        try {
            user = users.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email déjà utilisé", exception);
        }
        return createResponse(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        validateBcryptPasswordLength(request.password(), HttpStatus.UNAUTHORIZED);
        String email = normalizeEmail(request.email());
        AuthUser user = users.findByEmail(email)
                .filter(account -> passwordEncoder.matches(request.password(), account.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Email ou mot de passe incorrect"));
        return createResponse(user);
    }

    @Transactional
    public PartnerAccountResponse createPartner(CreatePartnerRequest request) {
        validateBcryptPasswordLength(request.password(), HttpStatus.BAD_REQUEST);
        String email = normalizeEmail(request.email());
        String partnerCode = request.partnerCode().trim();
        if (users.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email déjà utilisé");
        }
        if (users.existsByPartnerCode(partnerCode)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Code partenaire déjà utilisé");
        }

        AuthUser user = new AuthUser(
                email,
                passwordEncoder.encode(request.password()),
                request.nom().trim(),
                request.prenom().trim(),
                null);
        user.assignRole(UserRole.PARTNER, partnerCode);
        try {
            return PartnerAccountResponse.from(users.saveAndFlush(user));
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email ou code partenaire déjà utilisé", exception);
        }
    }

    @Transactional(readOnly = true)
    public List<PartnerAccountResponse> getPartners() {
        return users.findAll().stream()
                .filter(user -> user.getRoles().contains(UserRole.PARTNER))
                .map(PartnerAccountResponse::from)
                .toList();
    }

    private AuthResponse createResponse(AuthUser user) {
        return new AuthResponse(tokens.issue(user), "Bearer", tokens.getExpirationSeconds(), UserInfo.from(user));
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeTelephone(String telephone) {
        return telephone == null || telephone.isBlank() ? null : telephone;
    }

    private void validateBcryptPasswordLength(String password, HttpStatus status) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(status, "Le mot de passe dépasse la limite sécurisée de BCrypt");
        }
    }
}
