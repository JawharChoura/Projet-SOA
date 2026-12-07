package com.billetterie.booking.api;

import com.billetterie.booking.api.dto.AvailabilityResponse;
import com.billetterie.booking.api.dto.TripResponse;
import com.billetterie.booking.service.TripSearchService;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/trajets")
public class TripController {

    private final TripSearchService tripSearchService;

    public TripController(TripSearchService tripSearchService) {
        this.tripSearchService = tripSearchService;
    }

    @GetMapping
    public List<TripResponse> search(
            @RequestParam @NotBlank String origine,
            @RequestParam @NotBlank String destination,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return tripSearchService.search(origine, destination, date);
    }

    @GetMapping("/{id}/places")
    public AvailabilityResponse getAvailability(@PathVariable String id) {
        return tripSearchService.getAvailability(id);
    }
}
