package com.billetterie.partner.repository;

import com.billetterie.partner.model.PartnerBooking;
import java.util.Optional;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PartnerBookingRepository extends JpaRepository<PartnerBooking, UUID> {

    Optional<PartnerBooking> findByReservationId(String reservationId);

    List<PartnerBooking> findAllByTripIdInOrderByCreatedAtDesc(Collection<String> tripIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select booking from PartnerBooking booking where booking.partnerReference = :reference")
    Optional<PartnerBooking> findForUpdateByPartnerReference(@Param("reference") String reference);
}
