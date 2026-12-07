package com.billetterie.booking.repository;

import com.billetterie.booking.model.Reservation;
import com.billetterie.booking.model.ReservationStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingReservationRepository extends JpaRepository<Reservation, UUID> {
    Optional<Reservation> findByIdAndTravelerId(UUID id, UUID travelerId);

    List<Reservation> findAllByOrderByCreatedAtDesc();

    List<Reservation> findAllByStatusAndHoldExpiresAtLessThanEqual(
            ReservationStatus status,
            Instant expirationTime);

    List<Reservation> findAllByStatusAndInventoryReleasedFalse(ReservationStatus status);
}
