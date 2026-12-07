package com.billetterie.auth.api;

import com.billetterie.auth.api.dto.CreatePartnerRequest;
import com.billetterie.auth.api.dto.PartnerAccountResponse;
import com.billetterie.auth.service.AuthService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/partners")
public class AdminPartnerController {

    private final AuthService authService;

    public AdminPartnerController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping
    public List<PartnerAccountResponse> getPartners(@AuthenticationPrincipal Jwt jwt) {
        requireAdmin(jwt);
        return authService.getPartners();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PartnerAccountResponse createPartner(
            @Valid @RequestBody CreatePartnerRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        requireAdmin(jwt);
        return authService.createPartner(request);
    }

    private void requireAdmin(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        if (roles == null || !roles.contains("ADMIN")) {
            throw new AccessDeniedException("Accès réservé à l’administration");
        }
    }
}
