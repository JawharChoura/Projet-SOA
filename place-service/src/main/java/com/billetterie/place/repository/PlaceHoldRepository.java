package com.billetterie.place.repository;

import com.billetterie.place.model.HoldStatus;
import com.billetterie.place.model.PlaceHold;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlaceHoldRepository extends JpaRepository<PlaceHold, UUID> {

    Optional<PlaceHold> findByReservationId(String reservationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select hold from PlaceHold hold where hold.reservationId = :reservationId")
    Optional<PlaceHold> findByReservationIdForUpdate(@Param("reservationId") String reservationId);

    List<ExpiredHoldProjection> findAllByStatusAndExpiresAtLessThanEqual(HoldStatus status, Instant expiresAt);
}
