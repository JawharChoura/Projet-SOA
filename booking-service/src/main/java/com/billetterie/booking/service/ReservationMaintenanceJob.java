package com.billetterie.booking.service;

import com.billetterie.booking.api.BookingException;
import com.billetterie.booking.api.DownstreamServiceException;
import com.billetterie.booking.integration.grpc.PlaceInventoryClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ReservationMaintenanceJob {

    private static final Logger logger = LoggerFactory.getLogger(ReservationMaintenanceJob.class);

    private final BookingStore bookingStore;
    private final PlaceInventoryClient placeInventoryClient;

    public ReservationMaintenanceJob(
            BookingStore bookingStore,
            PlaceInventoryClient placeInventoryClient) {
        this.bookingStore = bookingStore;
        this.placeInventoryClient = placeInventoryClient;
    }

    @Scheduled(cron = "${booking.reservation.expiration-job-cron:*/30 * * * * *}")
    public void expireReservations() {
        bookingStore.findExpiredPendingReservations().forEach(reservation -> {
            try {
                placeInventoryClient.releasePlaces(reservation.getId().toString());
                bookingStore.expireReservation(reservation.getId());
            } catch (BookingException | DownstreamServiceException exception) {
                logger.warn("Could not release expired reservation {}", reservation.getId(), exception);
            }
        });

        bookingStore.findCancelledReservationsWithUnreleasedInventory().forEach(reservation -> {
            try {
                placeInventoryClient.releasePlaces(reservation.getId().toString());
                bookingStore.markInventoryReleased(reservation.getId());
            } catch (BookingException | DownstreamServiceException exception) {
                logger.warn("Inventory release retry failed for cancelled reservation {}", reservation.getId(),
                        exception);
            }
        });
    }
}
