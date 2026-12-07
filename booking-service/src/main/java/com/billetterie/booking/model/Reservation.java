package com.billetterie.booking.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "reservations")
public class Reservation {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "voyageur_id", nullable = false)
    private UUID travelerId;

    @Column(name = "trajet_id", nullable = false, length = 128)
    private String tripId;

    @Column(name = "nb_places", nullable = false)
    private int numberOfPlaces;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 16)
    private ReservationStatus status;

    @Column(name = "montant", nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "hold_expires_at", nullable = false)
    private Instant holdExpiresAt;

    @Column(name = "partner_ref", length = 128)
    private String partnerReference;

    @Column(name = "payment_method", length = 40)
    private String paymentMethod;

    @Column(name = "payment_reference", length = 128)
    private String paymentReference;

    @Column(name = "inventory_released", nullable = false)
    private boolean inventoryReleased;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected Reservation() {
    }

    public Reservation(
            UUID travelerId,
            String tripId,
            int numberOfPlaces,
            BigDecimal amount,
            Instant holdExpiresAt,
            Instant createdAt) {
        this(UUID.randomUUID(), travelerId, tripId, numberOfPlaces, amount, holdExpiresAt, createdAt);
    }

    public Reservation(
            UUID id,
            UUID travelerId,
            String tripId,
            int numberOfPlaces,
            BigDecimal amount,
            Instant holdExpiresAt,
            Instant createdAt) {
        this.id = id;
        this.travelerId = travelerId;
        this.tripId = tripId;
        this.numberOfPlaces = numberOfPlaces;
        this.amount = amount;
        this.holdExpiresAt = holdExpiresAt;
        this.createdAt = createdAt;
        this.status = ReservationStatus.EN_ATTENTE;
    }

    public void confirm(String partnerReference, String paymentMethod, String paymentReference) {
        requireStatus(ReservationStatus.EN_ATTENTE);
        this.partnerReference = partnerReference;
        this.paymentMethod = paymentMethod;
        this.paymentReference = paymentReference;
        this.status = ReservationStatus.CONFIRMEE;
    }

    public void cancel() {
        if (status == ReservationStatus.ANNULEE || status == ReservationStatus.EXPIREE) {
            throw new IllegalStateException("Reservation is already closed");
        }
        status = ReservationStatus.ANNULEE;
    }

    public void cancel(boolean inventoryReleased) {
        cancel();
        this.inventoryReleased = inventoryReleased;
    }

    public void expire() {
        requireStatus(ReservationStatus.EN_ATTENTE);
        status = ReservationStatus.EXPIREE;
        inventoryReleased = true;
    }

    public void markInventoryReleased() {
        inventoryReleased = true;
    }

    private void requireStatus(ReservationStatus expected) {
        if (status != expected) {
            throw new IllegalStateException("Reservation status must be " + expected);
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getTravelerId() {
        return travelerId;
    }

    public String getTripId() {
        return tripId;
    }

    public int getNumberOfPlaces() {
        return numberOfPlaces;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public Instant getHoldExpiresAt() {
        return holdExpiresAt;
    }

    public String getPartnerReference() {
        return partnerReference;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public boolean isInventoryReleased() {
        return inventoryReleased;
    }
}
