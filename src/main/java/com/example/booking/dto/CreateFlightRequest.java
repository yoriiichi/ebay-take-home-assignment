package com.example.booking.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record CreateFlightRequest(

        @NotBlank(message = "Flight number is required")
        String flightNumber,

        @Min(value = 1, message = "Total seats must be at least 1")
        int totalSeats
) {}
