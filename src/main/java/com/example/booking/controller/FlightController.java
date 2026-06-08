package com.example.booking.controller;

import com.example.booking.dto.CreateFlightRequest;
import com.example.booking.dto.FlightResponse;
import com.example.booking.service.BookingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/flights")
public class FlightController {

    private final BookingService bookingService;

    public FlightController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FlightResponse registerFlight(@RequestBody @Valid CreateFlightRequest request) {
        return bookingService.registerFlight(request);
    }

    @GetMapping("/{flightNumber}")
    public FlightResponse getFlight(@PathVariable String flightNumber) {
        return bookingService.getFlight(flightNumber);
    }
}
