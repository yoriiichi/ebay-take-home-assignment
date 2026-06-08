package com.example.booking.exception;

public class InsufficientSeatsException extends RuntimeException {

    private final String flightNumber;
    private final int availableSeats;
    private final int requestedSeats;

    public InsufficientSeatsException(String flightNumber, int availableSeats, int requestedSeats) {
        super(String.format(
                "Insufficient seats on flight %s: requested %d, available %d",
                flightNumber, requestedSeats, availableSeats));
        this.flightNumber   = flightNumber;
        this.availableSeats = availableSeats;
        this.requestedSeats = requestedSeats;
    }

    public String getFlightNumber()  { return flightNumber; }
    public int getAvailableSeats()   { return availableSeats; }
    public int getRequestedSeats()   { return requestedSeats; }
}
