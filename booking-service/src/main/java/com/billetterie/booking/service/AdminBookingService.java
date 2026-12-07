package com.billetterie.booking.service;

import com.billetterie.booking.api.dto.AdminReservationResponse;
import com.billetterie.booking.repository.BookingReservationRepository;
import com.billetterie.booking.repository.TicketRepository;
import com.billetterie.booking.repository.TravelerProfileRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminBookingService {

    private final BookingReservationRepository reservations;
    private final TravelerProfileRepository travelers;
    private final TicketRepository tickets;

    public AdminBookingService(
            BookingReservationRepository reservations,
            TravelerProfileRepository travelers,
            TicketRepository tickets) {
        this.reservations = reservations;
        this.travelers = travelers;
        this.tickets = tickets;
    }

    @Transactional(readOnly = true)
    public List<AdminReservationResponse> getReservations() {
        return reservations.findAllByOrderByCreatedAtDesc().stream()
                .map(reservation -> {
                    var traveler = travelers.findById(reservation.getTravelerId())
                            .orElseThrow(() -> new IllegalStateException(
                                    "Profil voyageur absent pour la réservation " + reservation.getId()));
                    var ticket = tickets.findByReservationId(reservation.getId()).orElse(null);
                    return AdminReservationResponse.from(reservation, traveler, ticket);
                })
                .toList();
    }
}
