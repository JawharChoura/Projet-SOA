package com.billetterie.booking.api;

import com.billetterie.booking.api.dto.TravelerResponse;
import com.billetterie.booking.service.BookingWorkflowService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/voyageurs")
public class TravelerController {

    private final BookingWorkflowService bookingWorkflowService;

    public TravelerController(BookingWorkflowService bookingWorkflowService) {
        this.bookingWorkflowService = bookingWorkflowService;
    }

    @GetMapping("/me")
    public TravelerResponse getProfile(@AuthenticationPrincipal Jwt jwt) {
        return bookingWorkflowService.getTraveler(CurrentUser.from(jwt));
    }
}
