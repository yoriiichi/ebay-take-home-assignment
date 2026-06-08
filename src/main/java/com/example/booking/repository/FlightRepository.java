package com.example.booking.repository;

import com.example.booking.model.Flight;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class FlightRepository {

    private final ConcurrentHashMap<String, Flight> store = new ConcurrentHashMap<>();

    public Optional<Flight> findByFlightNumber(String flightNumber) {
        return Optional.ofNullable(store.get(flightNumber));
    }

    public boolean existsByFlightNumber(String flightNumber) {
        return store.containsKey(flightNumber);
    }

    public Flight save(Flight flight) {
        store.put(flight.getFlightNumber(), flight);
        return flight;
    }

    /** Clears all data. Intended for use in integration tests only. */
    public void clear() {
        store.clear();
    }
}
