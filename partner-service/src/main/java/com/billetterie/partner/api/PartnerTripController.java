package com.billetterie.partner.api;

import com.billetterie.partner.api.dto.CreateTripRequest;
import com.billetterie.partner.api.dto.PartnerBookingResponse;
import com.billetterie.partner.api.dto.PartnerTripResponse;
import com.billetterie.partner.api.dto.UpdateTripRequest;
import com.billetterie.partner.service.PartnerTripManagementService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/partner")
public class PartnerTripController {

    private final PartnerTripManagementService tripService;

    public PartnerTripController(PartnerTripManagementService tripService) {
        this.tripService = tripService;
    }

    @GetMapping("/trips")
    public List<PartnerTripResponse> getTrips(@AuthenticationPrincipal Jwt jwt) {
        PartnerPrincipal principal = PartnerPrincipal.from(jwt);
        return tripService.getTrips(principal.partnerCode(), principal.admin());
    }

    @PostMapping("/trips")
    @ResponseStatus(HttpStatus.CREATED)
    public PartnerTripResponse createTrip(
            @Valid @RequestBody CreateTripRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        PartnerPrincipal principal = PartnerPrincipal.requirePartner(jwt);
        return tripService.createTrip(principal.partnerCode(), request);
    }

    @PutMapping("/trips/{id}")
    public PartnerTripResponse updateTrip(
            @PathVariable String id,
            @Valid @RequestBody UpdateTripRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        PartnerPrincipal principal = PartnerPrincipal.from(jwt);
        return tripService.updateTrip(id, principal.partnerCode(), principal.admin(), request);
    }

    @DeleteMapping("/trips/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retireTrip(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
        PartnerPrincipal principal = PartnerPrincipal.from(jwt);
        tripService.retireTrip(id, principal.partnerCode(), principal.admin());
    }

    @GetMapping("/trips/{id}/bookings")
    public List<PartnerBookingResponse> getBookings(
            @PathVariable String id,
            @AuthenticationPrincipal Jwt jwt) {
        PartnerPrincipal principal = PartnerPrincipal.from(jwt);
        return tripService.getBookings(id, principal.partnerCode(), principal.admin());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleInvalidRequest(MethodArgumentNotValidException exception) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getDefaultMessage())
                .filter(Objects::nonNull)
                .findFirst()
                .orElse("Les données du voyage sont invalides.");
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    private record PartnerPrincipal(boolean admin, String partnerCode) {

        private static PartnerPrincipal from(Jwt jwt) {
            List<String> roles = jwt.getClaimAsStringList("roles");
            if (roles != null && roles.contains("ADMIN")) {
                return new PartnerPrincipal(true, null);
            }
            if (roles != null && roles.contains("PARTNER")) {
                String partnerCode = jwt.getClaimAsString("partnerCode");
                if (partnerCode != null && !partnerCode.isBlank()) {
                    return new PartnerPrincipal(false, partnerCode);
                }
            }
            throw new AccessDeniedException("Accès réservé à l’administration ou aux partenaires");
        }

        private static PartnerPrincipal requirePartner(Jwt jwt) {
            List<String> roles = jwt.getClaimAsStringList("roles");
            String partnerCode = jwt.getClaimAsString("partnerCode");
            if (roles == null || !roles.contains("PARTNER") || partnerCode == null || partnerCode.isBlank()) {
                throw new AccessDeniedException("La création d’un voyage est réservée aux partenaires");
            }
            return new PartnerPrincipal(false, partnerCode);
        }
    }
}
