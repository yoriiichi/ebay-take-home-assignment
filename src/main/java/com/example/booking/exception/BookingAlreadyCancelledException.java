package com.example.booking.exception;

import java.util.UUID;

public class BookingAlreadyCancelledException extends RuntimeException {
    public BookingAlreadyCancelledException(UUID bookingId) {
        super("Booking is already cancelled: " + bookingId);
    }
}
