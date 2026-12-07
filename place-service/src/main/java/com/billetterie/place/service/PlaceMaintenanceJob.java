package com.billetterie.place.service;

import com.billetterie.place.grpc.AvailabilityStreamRegistry;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class PlaceMaintenanceJob {

    private final PlaceInventoryService placeInventoryService;
    private final AvailabilityStreamRegistry streamRegistry;

    public PlaceMaintenanceJob(
            PlaceInventoryService placeInventoryService,
            AvailabilityStreamRegistry streamRegistry) {
        this.placeInventoryService = placeInventoryService;
        this.streamRegistry = streamRegistry;
    }

    @Scheduled(cron = "${place.hold.release-job-cron:*/15 * * * * *}")
    public void releaseExpiredHolds() {
        placeInventoryService.expireHolds().forEach(streamRegistry::publish);
    }

    @Scheduled(fixedDelayString = "${place.availability.stream.keep-alive-seconds:20}000")
    public void sendAvailabilityHeartbeats() {
        for (String tripId : streamRegistry.activeTripIds()) {
            PlaceInventoryService.AvailabilitySnapshot snapshot =
                    placeInventoryService.getAvailability(tripId);
            if (snapshot.exists()) {
                streamRegistry.publishHeartbeat(snapshot);
            }
        }
    }
}
