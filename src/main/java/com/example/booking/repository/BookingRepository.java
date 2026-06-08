package com.example.booking.repository;

import com.example.booking.model.Booking;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class BookingRepository {

    private final ConcurrentHashMap<UUID, Booking> store = new ConcurrentHashMap<>();

    public Booking save(Booking booking) {
        store.put(booking.getBookingId(), booking);
        return booking;
    }

    public Optional<Booking> findById(UUID bookingId) {
        return Optional.ofNullable(store.get(bookingId));
    }

    /** Clears all data. Intended for use in integration tests only. */
    public void clear() {
        store.clear();
    }
}
