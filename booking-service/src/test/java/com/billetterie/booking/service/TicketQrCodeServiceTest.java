package com.billetterie.booking.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.billetterie.booking.model.Reservation;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class TicketQrCodeServiceTest {

    @Test
    void ticketQrCodeIsBase64EncodedPngImage() throws Exception {
        Reservation reservation = new Reservation(
                UUID.randomUUID(),
                "trip-1",
                1,
                new BigDecimal("45.50"),
                Instant.parse("2026-11-24T12:10:00Z"),
                Instant.parse("2026-11-24T12:00:00Z"));
        TicketQrCodeService service = new TicketQrCodeService(
                Clock.fixed(Instant.parse("2026-11-24T12:00:00Z"), ZoneOffset.UTC));

        TicketQrCodeService.TicketDetails details = service.createDetails(reservation);
        byte[] imageBytes = Base64.getDecoder().decode(details.qrCodeBase64());
        var image = ImageIO.read(new ByteArrayInputStream(imageBytes));
        var decoded = new MultiFormatReader().decode(
                new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(image))));

        assertEquals(300, image.getWidth());
        assertEquals(300, image.getHeight());
        assertNotNull(details.number());
        assertTrue(decoded.getText().contains(reservation.getId().toString()));
    }
}
