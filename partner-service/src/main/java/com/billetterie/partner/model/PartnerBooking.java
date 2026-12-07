package com.billetterie.partner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "partner_bookings", uniqueConstraints = {
        @UniqueConstraint(name = "uk_partner_bookings_reference", columnNames = "partner_ref"),
        @UniqueConstraint(name = "uk_partner_bookings_reservation", columnNames = "reservation_id")
})
public class PartnerBooking {

    @Id
    @Column(name = "booking_id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "partner_ref", nullable = false, length = 64)
    private String partnerReference;

    @Column(name = "reservation_id", nullable = false, length = 64)
    private String reservationId;

    @Column(name = "trip_id", nullable = false, length = 128)
    private String tripId;

    @Column(name = "number_of_places", nullable = false)
    private int numberOfPlaces;

    @Column(name = "traveler_last_name", nullable = false, length = 100)
    private String travelerLastName;

    @Column(name = "traveler_first_name", nullable = false, length = 100)
    private String travelerFirstName;

    @Column(name = "traveler_email", nullable = false, length = 320)
    private String travelerEmail;

    @Column(name = "traveler_phone", length = 16)
    private String travelerPhone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PartnerBookingStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected PartnerBooking() {
    }

    public PartnerBooking(
            String partnerReference,
            String reservationId,
            String tripId,
            int numberOfPlaces,
            String travelerLastName,
            String travelerFirstName,
            String travelerEmail,
            String travelerPhone,
            Instant createdAt) {
        this.id = UUID.randomUUID();
        this.partnerReference = partnerReference;
        this.reservationId = reservationId;
        this.tripId = tripId;
        this.numberOfPlaces = numberOfPlaces;
        this.travelerLastName = travelerLastName;
        this.travelerFirstName = travelerFirstName;
        this.travelerEmail = travelerEmail;
        this.travelerPhone = travelerPhone;
        this.status = PartnerBookingStatus.CONFIRMEE;
        this.createdAt = createdAt;
    }

    public void cancel() {
        if (status == PartnerBookingStatus.ANNULEE) {
            throw new IllegalStateException("La réservation est déjà annulée");
        }
        status = PartnerBookingStatus.ANNULEE;
    }

    public String getPartnerReference() {
        return partnerReference;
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

    public String getTravelerLastName() {
        return travelerLastName;
    }

    public String getTravelerFirstName() {
        return travelerFirstName;
    }

    public String getTravelerEmail() {
        return travelerEmail;
    }

    public String getTravelerPhone() {
        return travelerPhone;
    }

    public PartnerBookingStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
