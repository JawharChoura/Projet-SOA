package com.billetterie.booking.service;

import com.billetterie.booking.api.BookingException;
import com.billetterie.booking.model.Reservation;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.qrcode.QRCodeWriter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class TicketQrCodeService {

    private final Clock clock;

    public TicketQrCodeService(Clock clock) {
        this.clock = clock;
    }

    public TicketDetails createDetails(Reservation reservation) {
        String number = "BIL-" + LocalDate.now(clock).format(DateTimeFormatter.BASIC_ISO_DATE)
                + "-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
        String content = "{\"ticket\":\"" + number + "\",\"reservationId\":\""
                + reservation.getId() + "\",\"tripId\":\"" + reservation.getTripId() + "\"}";
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            var matrix = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 300, 300);
            MatrixToImageWriter.writeToStream(matrix, "PNG", output);
            return new TicketDetails(number, Base64.getEncoder().encodeToString(output.toByteArray()));
        } catch (WriterException | IOException exception) {
            throw new BookingException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Impossible de générer le QR code du billet", exception);
        }
    }

    public record TicketDetails(String number, String qrCodeBase64) {
    }
}
