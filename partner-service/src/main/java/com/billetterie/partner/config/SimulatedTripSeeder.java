package com.billetterie.partner.config;

import com.billetterie.partner.model.PartnerTrip;
import com.billetterie.partner.model.VehicleType;
import com.billetterie.partner.repository.PartnerTripRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = "partner.mode", havingValue = "SIMULATED", matchIfMissing = true)
public class SimulatedTripSeeder implements ApplicationRunner {

    private static final DateTimeFormatter DATE_ID_FORMAT = DateTimeFormatter.BASIC_ISO_DATE;
    private final PartnerTripRepository trips;
    private final Clock clock;
    private final int daysAhead;
    private final int capacity;
    private final BigDecimal price;

    public SimulatedTripSeeder(
            PartnerTripRepository trips,
            Clock clock,
            @Value("${partner.simulated.seed-days-ahead:14}") int daysAhead,
            @Value("${partner.simulated.capacity:50}") int capacity,
            @Value("${partner.simulated.price:45.50}") BigDecimal price) {
        if (daysAhead < 1 || daysAhead > 90 || capacity < 1 || price.signum() < 0) {
            throw new IllegalArgumentException("Configuration des trajets simulés invalide");
        }
        this.trips = trips;
        this.clock = clock;
        this.daysAhead = daysAhead;
        this.capacity = capacity;
        this.price = price;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        LocalDate today = LocalDate.now(clock);
        for (int day = 1; day <= daysAhead; day++) {
            LocalDate travelDate = today.plusDays(day);
            String suffix = travelDate.format(DATE_ID_FORMAT);
            addIfMissing(
                    "TUN-SFX-" + suffix + "-0800",
                    "SIM-TUN-SFX-" + suffix + "-0800",
                    "Tunis",
                    "Sfax",
                    travelDate,
                    8,
                    0);
            addIfMissing(
                    "SFX-TUN-" + suffix + "-1400",
                    "SIM-SFX-TUN-" + suffix + "-1400",
                    "Sfax",
                    "Tunis",
                    travelDate,
                    14,
                    0);
        }
    }

    private void addIfMissing(
            String id,
            String partnerCode,
            String origin,
            String destination,
            LocalDate date,
            int departureHour,
            int departureMinute) {
        if (trips.existsById(id)) {
            return;
        }
        OffsetDateTime departure = date.atTime(departureHour, departureMinute).atOffset(ZoneOffset.UTC);
        trips.save(new PartnerTrip(
                id,
                partnerCode,
                origin,
                destination,
                departure,
                departure.plusHours(3).plusMinutes(30),
                price,
                capacity,
                VehicleType.BUS));
    }
}
