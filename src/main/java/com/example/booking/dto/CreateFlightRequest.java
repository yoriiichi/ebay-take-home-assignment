package com.example.booking.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CreateFlightRequest(

        @NotBlank(message = "Flight number is required")
        @Pattern(
                regexp = "[A-Z]{2}[0-9]{3,4}",
                message = "Must be a valid IATA flight number (e.g. AA100, LH3001)"
        )
        String flightNumber,

        @Min(value = 1, message = "Total seats must be at least 1")
        int totalSeats
) {}
