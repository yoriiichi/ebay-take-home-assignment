package com.example.booking.service;

import com.example.booking.dto.BookingResponse;
import com.example.booking.dto.CreateBookingRequest;
import com.example.booking.dto.CreateFlightRequest;
import com.example.booking.dto.FlightResponse;
import com.example.booking.exception.BookingAlreadyCancelledException;
import com.example.booking.exception.BookingNotFoundException;
import com.example.booking.exception.FlightAlreadyExistsException;
import com.example.booking.exception.FlightNotFoundException;
import com.example.booking.exception.InsufficientSeatsException;
import com.example.booking.model.Booking;
import com.example.booking.model.BookingStatus;
import com.example.booking.model.Flight;
import com.example.booking.repository.BookingRepository;
import com.example.booking.repository.FlightRepository;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

@Service
public class BookingService {

    private final FlightRepository flightRepository;
    private final BookingRepository bookingRepository;

    /**
     * Per-flight locks. Using a lock per flight number means concurrent
     * bookings on different flights proceed in parallel, while concurrent
     * bookings on the same flight are serialised — preventing overbooking
     * without a global bottleneck.
     */
    private final ConcurrentHashMap<String, ReentrantLock> flightLocks = new ConcurrentHashMap<>();

    public BookingService(FlightRepository flightRepository, BookingRepository bookingRepository) {
        this.flightRepository  = flightRepository;
        this.bookingRepository = bookingRepository;
    }

    // -------------------------------------------------------------------------
    // Flight operations
    // -------------------------------------------------------------------------

    public FlightResponse registerFlight(CreateFlightRequest request) {
        if (flightRepository.existsByFlightNumber(request.flightNumber())) {
            throw new FlightAlreadyExistsException(request.flightNumber());
        }
        Flight flight = new Flight(request.flightNumber(), request.totalSeats());
        flightRepository.save(flight);
        return FlightResponse.from(flight);
    }

    public FlightResponse getFlight(String flightNumber) {
        Flight flight = flightRepository.findByFlightNumber(flightNumber)
                .orElseThrow(() -> new FlightNotFoundException(flightNumber));
        return FlightResponse.from(flight);
    }

    // -------------------------------------------------------------------------
    // Booking operations
    // -------------------------------------------------------------------------

    public BookingResponse createBooking(CreateBookingRequest request) {
        // Fail fast if the flight doesn't exist (no lock needed for this read)
        Flight flight = flightRepository.findByFlightNumber(request.flightNumber())
                .orElseThrow(() -> new FlightNotFoundException(request.flightNumber()));

        ReentrantLock lock = flightLocks.computeIfAbsent(request.flightNumber(), k -> new ReentrantLock());
        lock.lock();
        try {
            // Re-read availableSeats inside the lock for an accurate value
            if (flight.getAvailableSeats() < request.numberOfSeats()) {
                throw new InsufficientSeatsException(
                        request.flightNumber(),
                        flight.getAvailableSeats(),
                        request.numberOfSeats()
                );
            }
            flight.setAvailableSeats(flight.getAvailableSeats() - request.numberOfSeats());

            Booking booking = new Booking(
                    request.flightNumber(),
                    request.passengerName(),
                    request.passengerEmail(),
                    request.numberOfSeats()
            );
            bookingRepository.save(booking);
            return BookingResponse.from(booking);
        } finally {
            lock.unlock();
        }
    }

    public void cancelBooking(UUID bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new BookingNotFoundException(bookingId));

        // Acquire the flight lock before modifying status or seat count.
        // The status is re-checked inside the lock to handle concurrent cancel requests.
        ReentrantLock lock = flightLocks.computeIfAbsent(booking.getFlightNumber(), k -> new ReentrantLock());
        lock.lock();
        try {
            if (booking.getStatus() == BookingStatus.CANCELLED) {
                throw new BookingAlreadyCancelledException(bookingId);
            }
            booking.setStatus(BookingStatus.CANCELLED);

            Flight flight = flightRepository.findByFlightNumber(booking.getFlightNumber())
                    .orElseThrow(() -> new FlightNotFoundException(booking.getFlightNumber()));
            flight.setAvailableSeats(flight.getAvailableSeats() + booking.getNumberOfSeats());
        } finally {
            lock.unlock();
        }
    }
}
