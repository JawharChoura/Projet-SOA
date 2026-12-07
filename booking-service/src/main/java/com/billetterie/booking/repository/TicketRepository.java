package com.billetterie.booking.repository;

import com.billetterie.booking.model.Ticket;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketRepository extends JpaRepository<Ticket, UUID> {
    Optional<Ticket> findByReservationId(UUID reservationId);
}
