package com.billetterie.booking.repository;

import com.billetterie.booking.model.TravelerProfile;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TravelerProfileRepository extends JpaRepository<TravelerProfile, UUID> {
    Optional<TravelerProfile> findByUserId(UUID userId);
}
