package com.example.booking.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CreateBookingRequest(

        @NotBlank(message = "Flight number is required")
        @Pattern(
                regexp = "[A-Z]{2}[0-9]{3,4}",
                message = "Must be a valid IATA flight number (e.g. AA100, LH3001)"
        )
        String flightNumber,

        @NotBlank(message = "Passenger name is required")
        String passengerName,

        @NotBlank(message = "Passenger email is required")
        @Email(message = "Must be a valid email address")
        String passengerEmail,

        @Min(value = 1, message = "Number of seats must be at least 1")
        int numberOfSeats
) {}
