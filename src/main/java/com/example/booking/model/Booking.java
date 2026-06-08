package com.example.booking.model;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Represents a confirmed or cancelled flight booking.
 * status is volatile so reads outside the per-flight lock reflect the latest state.
 * Writes to status must be made while holding the corresponding ReentrantLock.
 */
public class Booking {

    private final UUID bookingId;
    private final String flightNumber;
    private final String passengerName;
    private final String passengerEmail;
    private final int numberOfSeats;
    private volatile BookingStatus status;
    private final LocalDateTime createdAt;

    public Booking(String flightNumber, String passengerName, String passengerEmail, int numberOfSeats) {
        this.bookingId     = UUID.randomUUID();
        this.flightNumber  = flightNumber;
        this.passengerName = passengerName;
        this.passengerEmail = passengerEmail;
        this.numberOfSeats = numberOfSeats;
        this.status        = BookingStatus.CONFIRMED;
        this.createdAt     = LocalDateTime.now();
    }

    public UUID getBookingId()        { return bookingId; }
    public String getFlightNumber()   { return flightNumber; }
    public String getPassengerName()  { return passengerName; }
    public String getPassengerEmail() { return passengerEmail; }
    public int getNumberOfSeats()     { return numberOfSeats; }
    public BookingStatus getStatus()  { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    /** Must only be called while holding the corresponding ReentrantLock. */
    public void setStatus(BookingStatus status) { this.status = status; }
}
