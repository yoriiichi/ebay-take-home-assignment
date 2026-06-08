package com.example.booking.dto;

import com.example.booking.model.Booking;
import com.example.booking.model.BookingStatus;

import java.time.LocalDateTime;
import java.util.UUID;

public record BookingResponse(
        UUID bookingId,
        String flightNumber,
        String passengerName,
        String passengerEmail,
        int numberOfSeats,
        BookingStatus status,
        LocalDateTime createdAt
) {
    public static BookingResponse from(Booking booking) {
        return new BookingResponse(
                booking.getBookingId(),
                booking.getFlightNumber(),
                booking.getPassengerName(),
                booking.getPassengerEmail(),
                booking.getNumberOfSeats(),
                booking.getStatus(),
                booking.getCreatedAt()
        );
    }
}
