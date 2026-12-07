package com.billetterie.place.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "place_holds")
public class PlaceHold {

    @Id
    @Column(name = "hold_id", nullable = false)
    private UUID holdId;

    @Column(name = "reservation_id", nullable = false, unique = true, length = 128)
    private String reservationId;

    @Column(name = "trajet_id", nullable = false, length = 100)
    private String tripId;

    @Column(name = "nb_places", nullable = false)
    private int numberOfPlaces;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private HoldStatus status;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected PlaceHold() {
    }

    public PlaceHold(String reservationId, String tripId, int numberOfPlaces, Instant expiresAt) {
        this.holdId = UUID.randomUUID();
        this.reservationId = reservationId;
        this.tripId = tripId;
        this.numberOfPlaces = numberOfPlaces;
        this.status = HoldStatus.ACTIVE;
        this.expiresAt = expiresAt;
    }

    public UUID getHoldId() {
        return holdId;
    }

    public String getReservationId() {
        return reservationId;
    }

    public String getTripId() {
        return tripId;
    }

    public int getNumberOfPlaces() {
        return numberOfPlaces;
    }

    public HoldStatus getStatus() {
        return status;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void confirm() {
        status = HoldStatus.CONFIRMED;
    }

    public void release() {
        status = HoldStatus.RELEASED;
    }

    public void expire() {
        status = HoldStatus.EXPIRED;
    }
}
