package com.billetterie.booking.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReservationTest {

    @Test
    void confirmationStoresPartnerAndPaymentReferencesOnlyForPendingReservations() {
        Reservation reservation = new Reservation(
                UUID.randomUUID(),
                "trip-1",
                2,
                new BigDecimal("91.00"),
                Instant.parse("2026-11-24T12:10:00Z"),
                Instant.parse("2026-11-24T12:00:00Z"));

        reservation.confirm("PARTNER-123", "CARD", "PAY-123");

        assertEquals(ReservationStatus.CONFIRMEE, reservation.getStatus());
        assertEquals("PARTNER-123", reservation.getPartnerReference());
        assertEquals("PAY-123", reservation.getPaymentReference());
        assertThrows(IllegalStateException.class,
                () -> reservation.confirm("PARTNER-456", "CARD", "PAY-456"));
    }

    @Test
    void cancellationAndExpirationAreTerminalForConfirmation() {
        Reservation cancelled = new Reservation(
                UUID.randomUUID(), "trip-1", 1, new BigDecimal("45.50"),
                Instant.parse("2026-11-24T12:10:00Z"), Instant.parse("2026-11-24T12:00:00Z"));
        cancelled.cancel();
        assertThrows(IllegalStateException.class,
                () -> cancelled.confirm("PARTNER-123", "CARD", "PAY-123"));

        Reservation expired = new Reservation(
                UUID.randomUUID(), "trip-1", 1, new BigDecimal("45.50"),
                Instant.parse("2026-11-24T11:59:00Z"), Instant.parse("2026-11-24T11:50:00Z"));
        expired.expire();
        assertThrows(IllegalStateException.class,
                () -> expired.confirm("PARTNER-123", "CARD", "PAY-123"));
    }
}
