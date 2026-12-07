package com.billetterie.partner.repository;

import com.billetterie.partner.model.PartnerTrip;
import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PartnerTripRepository extends JpaRepository<PartnerTrip, String> {

    List<PartnerTrip> findByOriginIgnoreCaseAndDestinationIgnoreCaseAndDepartureAtGreaterThanEqualAndDepartureAtLessThanAndAvailablePlacesGreaterThanOrderByDepartureAtAsc(
            String origin,
            String destination,
            OffsetDateTime start,
            OffsetDateTime end,
            int minimumAvailablePlaces);

    List<PartnerTrip> findAllByActiveTrueAndOriginIgnoreCaseAndDestinationIgnoreCaseAndDepartureAtGreaterThanEqualAndDepartureAtLessThanAndAvailablePlacesGreaterThanOrderByDepartureAtAsc(
            String origin,
            String destination,
            OffsetDateTime start,
            OffsetDateTime end,
            int minimumAvailablePlaces);

    List<PartnerTrip> findAllByPartnerCodeOrderByDepartureAtAsc(String partnerCode);

    List<PartnerTrip> findAllByOrderByDepartureAtAsc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select trip from PartnerTrip trip where trip.id = :id")
    Optional<PartnerTrip> findForUpdateById(@Param("id") String id);
}
