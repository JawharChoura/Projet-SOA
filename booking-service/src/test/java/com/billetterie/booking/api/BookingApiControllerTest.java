package com.billetterie.booking.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.billetterie.booking.api.dto.AvailabilityResponse;
import com.billetterie.booking.api.dto.ReservationResponse;
import com.billetterie.booking.api.dto.TicketResponse;
import com.billetterie.booking.api.dto.TravelerResponse;
import com.billetterie.booking.api.dto.TripResponse;
import com.billetterie.booking.config.SecurityConfiguration;
import com.billetterie.booking.service.AdminBookingService;
import com.billetterie.booking.service.BookingWorkflowService;
import com.billetterie.booking.service.TripSearchService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest
@Import(SecurityConfiguration.class)
class BookingApiControllerTest {

    private static final UUID RESERVATION_ID = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");
    private static final UUID TRAVELER_ID = UUID.fromString("123e4567-e89b-12d3-a456-426614174001");
    private static final UUID USER_ID = UUID.fromString("123e4567-e89b-12d3-a456-426614174002");

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private BookingWorkflowService bookingWorkflowService;

    @MockBean
    private TripSearchService tripSearchService;

    @MockBean
    private AdminBookingService adminBookingService;

    @Test
    void adminReservationEndpointRequiresAdminRole() throws Exception {
        when(adminBookingService.getReservations()).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/admin/reservations")
                        .with(jwt().jwt(token -> token.claim("roles", List.of("ADMIN")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        mockMvc.perform(get("/api/v1/admin/reservations")
                        .with(jwt().jwt(token -> token.claim("roles", List.of("TRAVELER")))))
                .andExpect(status().isForbidden());

        verify(adminBookingService).getReservations();
    }

    @Test
    void publicTripSearchAndAvailabilityEndpointsAreWired() throws Exception {
        when(tripSearchService.search("Tunis", "Sfax", LocalDate.parse("2026-11-25")))
                .thenReturn(List.of(new TripResponse(
                        "trip-1", "Tunis", "Sfax",
                        OffsetDateTime.parse("2026-11-25T08:00:00Z"),
                        OffsetDateTime.parse("2026-11-25T11:30:00Z"),
                        new BigDecimal("45.50"), 12, "BUS")));
        when(tripSearchService.getAvailability("trip-1"))
                .thenReturn(new AvailabilityResponse("trip-1", 12));

        mockMvc.perform(get("/api/v1/trajets")
                        .param("origine", "Tunis")
                        .param("destination", "Sfax")
                        .param("date", "2026-11-25"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("trip-1"))
                .andExpect(jsonPath("$[0].vehicleType").value("BUS"))
                .andExpect(jsonPath("$[0].placesDisponibles").value(12));

        mockMvc.perform(get("/api/v1/trajets/trip-1/places"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trajetId").value("trip-1"))
                .andExpect(jsonPath("$.placesDisponibles").value(12));
    }

    @Test
    void reservationAndTravelerEndpointsRequireJwtAndReturnContractBodies() throws Exception {
        ReservationResponse reservation = new ReservationResponse(
                RESERVATION_ID, TRAVELER_ID, "trip-1", 2, "EN_ATTENTE", new BigDecimal("91.00"),
                Instant.parse("2026-11-24T12:10:00Z"), null, Instant.parse("2026-11-24T12:00:00Z"));
        when(bookingWorkflowService.createReservation(any(), any())).thenReturn(reservation);
        when(bookingWorkflowService.getReservation(eq(RESERVATION_ID), any())).thenReturn(reservation);
        when(bookingWorkflowService.confirmReservation(eq(RESERVATION_ID), any(), any())).thenReturn(reservation);
        when(bookingWorkflowService.getTicket(eq(RESERVATION_ID), any())).thenReturn(new TicketResponse(
                TRAVELER_ID, RESERVATION_ID, "BIL-TEST", "base64png", Instant.parse("2026-11-24T12:00:00Z")));
        when(bookingWorkflowService.getTraveler(any())).thenReturn(new TravelerResponse(
                TRAVELER_ID, USER_ID, "Voyageur", "Test", "traveler@example.test", null));

        mockMvc.perform(post("/api/v1/reservations")
                        .with(jwt().jwt(token -> token.subject(USER_ID.toString())
                                .claim("email", "traveler@example.test")))
                        .contentType("application/json")
                        .content("{\"trajetId\":\"trip-1\",\"nbPlaces\":2}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.statut").value("EN_ATTENTE"))
                .andExpect(jsonPath("$.montant").value(91.00));

        mockMvc.perform(get("/api/v1/reservations/{id}", RESERVATION_ID)
                        .with(jwt().jwt(token -> token.subject(USER_ID.toString())
                                .claim("email", "traveler@example.test"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(RESERVATION_ID.toString()));

        mockMvc.perform(post("/api/v1/reservations/{id}/confirm", RESERVATION_ID)
                        .with(jwt().jwt(token -> token.subject(USER_ID.toString())
                                .claim("email", "traveler@example.test"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("EN_ATTENTE"));

        mockMvc.perform(delete("/api/v1/reservations/{id}", RESERVATION_ID)
                        .with(jwt().jwt(token -> token.subject(USER_ID.toString())
                                .claim("email", "traveler@example.test"))))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/reservations/{id}/billet", RESERVATION_ID)
                        .with(jwt().jwt(token -> token.subject(USER_ID.toString())
                                .claim("email", "traveler@example.test"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numero").value("BIL-TEST"));

        mockMvc.perform(get("/api/v1/voyageurs/me")
                        .with(jwt().jwt(token -> token.subject(USER_ID.toString())
                                .claim("email", "traveler@example.test"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("traveler@example.test"));
    }
}
