package com.billetterie.place.repository;

import com.billetterie.place.model.TripPlaces;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TripPlacesRepository extends JpaRepository<TripPlaces, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select trip from TripPlaces trip where trip.tripId = :tripId")
    Optional<TripPlaces> findByTripIdForUpdate(@Param("tripId") String tripId);
}
