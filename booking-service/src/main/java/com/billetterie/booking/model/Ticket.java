package com.billetterie.booking.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "tickets")
public class Ticket {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "reservation_id", nullable = false, unique = true)
    private UUID reservationId;

    @Column(name = "numero", nullable = false, unique = true, length = 40)
    private String number;

    @Column(name = "qr_code", nullable = false, columnDefinition = "TEXT")
    private String qrCode;

    @Column(name = "issued_at", nullable = false)
    private Instant issuedAt;

    protected Ticket() {
    }

    public Ticket(UUID reservationId, String number, String qrCode, Instant issuedAt) {
        this.id = UUID.randomUUID();
        this.reservationId = reservationId;
        this.number = number;
        this.qrCode = qrCode;
        this.issuedAt = issuedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getReservationId() {
        return reservationId;
    }

    public String getNumber() {
        return number;
    }

    public String getQrCode() {
        return qrCode;
    }

    public Instant getIssuedAt() {
        return issuedAt;
    }
}
