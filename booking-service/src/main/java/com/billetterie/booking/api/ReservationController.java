package com.billetterie.booking.api;

import com.billetterie.booking.api.dto.ConfirmReservationRequest;
import com.billetterie.booking.api.dto.CreateReservationRequest;
import com.billetterie.booking.api.dto.ReservationResponse;
import com.billetterie.booking.api.dto.TicketResponse;
import com.billetterie.booking.service.BookingWorkflowService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ReservationController {

    private final BookingWorkflowService bookingWorkflowService;

    public ReservationController(BookingWorkflowService bookingWorkflowService) {
        this.bookingWorkflowService = bookingWorkflowService;
    }

    @PostMapping("/reservations")
    public ResponseEntity<ReservationResponse> createReservation(
            @Valid @RequestBody CreateReservationRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        ReservationResponse response = bookingWorkflowService.createReservation(CurrentUser.from(jwt), request);
        return ResponseEntity.created(URI.create("/api/v1/reservations/" + response.id()))
                .body(response);
    }

    @GetMapping("/reservations/{id}")
    public ReservationResponse getReservation(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt) {
        return bookingWorkflowService.getReservation(id, CurrentUser.from(jwt));
    }

    @DeleteMapping("/reservations/{id}")
    public ResponseEntity<Void> cancelReservation(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt) {
        bookingWorkflowService.cancelReservation(id, CurrentUser.from(jwt));
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @PostMapping("/reservations/{id}/confirm")
    public ReservationResponse confirmReservation(
            @PathVariable UUID id,
            @Valid @RequestBody(required = false) ConfirmReservationRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return bookingWorkflowService.confirmReservation(id, CurrentUser.from(jwt), request);
    }

    @GetMapping("/reservations/{id}/billet")
    public TicketResponse getTicket(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt) {
        return bookingWorkflowService.getTicket(id, CurrentUser.from(jwt));
    }
}
