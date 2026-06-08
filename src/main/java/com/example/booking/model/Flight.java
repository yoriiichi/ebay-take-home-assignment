package com.example.booking.model;

/**
 * Represents a flight with a fixed capacity.
 * availableSeats is volatile so reads outside a lock (e.g. GET /flights) see
 * the most recently written value without requiring a full memory barrier.
 * All writes to availableSeats must be made while holding the per-flight
 * ReentrantLock managed in BookingService.
 */
public class Flight {

    private final String flightNumber;
    private final int totalSeats;
    private volatile int availableSeats;

    public Flight(String flightNumber, int totalSeats) {
        this.flightNumber = flightNumber;
        this.totalSeats = totalSeats;
        this.availableSeats = totalSeats;
    }

    public String getFlightNumber() { return flightNumber; }
    public int getTotalSeats()      { return totalSeats; }
    public int getAvailableSeats()  { return availableSeats; }

    /** Must only be called while holding the corresponding ReentrantLock. */
    public void setAvailableSeats(int availableSeats) {
        this.availableSeats = availableSeats;
    }
}
