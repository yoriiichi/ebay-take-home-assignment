package com.example.booking;

import com.example.booking.dto.CreateFlightRequest;
import com.example.booking.service.BookingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final BookingService bookingService;

    public DataSeeder(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @Override
    public void run(ApplicationArguments args) {
        bookingService.registerFlight(new CreateFlightRequest("AA100", 150));
        bookingService.registerFlight(new CreateFlightRequest("BA200", 100));
        bookingService.registerFlight(new CreateFlightRequest("LH300", 200));
        log.info("Seeded 3 flights: AA100 (150 seats), BA200 (100 seats), LH300 (200 seats)");
    }
}
