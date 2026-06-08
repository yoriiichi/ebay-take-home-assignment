package com.example.booking;

import com.example.booking.dto.CreateFlightRequest;
import com.example.booking.repository.BookingRepository;
import com.example.booking.repository.FlightRepository;
import com.example.booking.service.BookingService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class BookingIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FlightRepository flightRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private BookingService bookingService;

    @BeforeEach
    void setUp() {
        // Clear all in-memory state between tests for full isolation
        bookingRepository.clear();
        flightRepository.clear();

        // Re-seed test flights
        bookingService.registerFlight(new CreateFlightRequest("AA100", 150));
        bookingService.registerFlight(new CreateFlightRequest("FULL01", 2)); // tiny capacity for overbooking tests
    }

    // -------------------------------------------------------------------------
    // POST /api/bookings — happy path
    // -------------------------------------------------------------------------

    @Test
    void createBooking_withValidPayload_returns201AndBookingId() throws Exception {
        String payload = """
                {
                  "flightNumber": "AA100",
                  "passengerName": "Jane Doe",
                  "passengerEmail": "jane@example.com",
                  "numberOfSeats": 2
                }
                """;

        mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookingId").isNotEmpty())
                .andExpect(jsonPath("$.flightNumber").value("AA100"))
                .andExpect(jsonPath("$.passengerName").value("Jane Doe"))
                .andExpect(jsonPath("$.numberOfSeats").value(2))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void createBooking_reducesAvailableSeats() throws Exception {
        String payload = """
                {
                  "flightNumber": "AA100",
                  "passengerName": "Jane Doe",
                  "passengerEmail": "jane@example.com",
                  "numberOfSeats": 10
                }
                """;

        mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/flights/AA100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableSeats").value(140));
    }

    // -------------------------------------------------------------------------
    // POST /api/bookings — error cases
    // -------------------------------------------------------------------------

    @Test
    void createBooking_withNonExistentFlight_returns404() throws Exception {
        String payload = """
                {
                  "flightNumber": "GHOST99",
                  "passengerName": "Jane Doe",
                  "passengerEmail": "jane@example.com",
                  "numberOfSeats": 1
                }
                """;

        mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Flight Not Found"));
    }

    @Test
    void createBooking_whenNoSeatsAvailable_returns409WithContext() throws Exception {
        // Fill FULL01 to capacity
        String fillPayload = """
                {
                  "flightNumber": "FULL01",
                  "passengerName": "First Passenger",
                  "passengerEmail": "first@example.com",
                  "numberOfSeats": 2
                }
                """;
        mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fillPayload))
                .andExpect(status().isCreated());

        // Attempt to book one more seat
        String overBookPayload = """
                {
                  "flightNumber": "FULL01",
                  "passengerName": "Late Arrival",
                  "passengerEmail": "late@example.com",
                  "numberOfSeats": 1
                }
                """;
        mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(overBookPayload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Insufficient Seats"))
                .andExpect(jsonPath("$.availableSeats").value(0))
                .andExpect(jsonPath("$.requestedSeats").value(1));
    }

    @Test
    void createBooking_withBlankPassengerName_returns400() throws Exception {
        String payload = """
                {
                  "flightNumber": "AA100",
                  "passengerName": "",
                  "passengerEmail": "jane@example.com",
                  "numberOfSeats": 1
                }
                """;

        mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation Failed"))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("passengerName")));
    }

    @Test
    void createBooking_withInvalidEmail_returns400() throws Exception {
        String payload = """
                {
                  "flightNumber": "AA100",
                  "passengerName": "Jane Doe",
                  "passengerEmail": "not-an-email",
                  "numberOfSeats": 1
                }
                """;

        mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation Failed"));
    }

    // -------------------------------------------------------------------------
    // DELETE /api/bookings/{bookingId}
    // -------------------------------------------------------------------------

    @Test
    void cancelBooking_returns204AndRestoresSeats() throws Exception {
        // Create a booking for 5 seats
        String payload = """
                {
                  "flightNumber": "AA100",
                  "passengerName": "Jane Doe",
                  "passengerEmail": "jane@example.com",
                  "numberOfSeats": 5
                }
                """;
        String responseBody = mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        String bookingId = objectMapper.readTree(responseBody).get("bookingId").asText();

        // Cancel it
        mockMvc.perform(delete("/api/bookings/" + bookingId))
                .andExpect(status().isNoContent());

        // Confirm seats are restored to full capacity
        mockMvc.perform(get("/api/flights/AA100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableSeats").value(150));
    }

    @Test
    void cancelBooking_withUnknownId_returns404() throws Exception {
        mockMvc.perform(delete("/api/bookings/00000000-0000-0000-0000-000000000000"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Booking Not Found"));
    }

    @Test
    void cancelBooking_twice_returns409() throws Exception {
        String payload = """
                {
                  "flightNumber": "AA100",
                  "passengerName": "Jane Doe",
                  "passengerEmail": "jane@example.com",
                  "numberOfSeats": 1
                }
                """;
        String responseBody = mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        String bookingId = objectMapper.readTree(responseBody).get("bookingId").asText();

        // First cancel — succeeds
        mockMvc.perform(delete("/api/bookings/" + bookingId))
                .andExpect(status().isNoContent());

        // Second cancel — must be rejected
        mockMvc.perform(delete("/api/bookings/" + bookingId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Booking Already Cancelled"));
    }

    // -------------------------------------------------------------------------
    // POST /api/flights
    // -------------------------------------------------------------------------

    @Test
    void registerFlight_withDuplicateFlightNumber_returns409() throws Exception {
        // AA100 was seeded in @BeforeEach
        String payload = """
                {
                  "flightNumber": "AA100",
                  "totalSeats": 50
                }
                """;

        mockMvc.perform(post("/api/flights")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Flight Already Exists"));
    }

    @Test
    void registerFlight_withValidPayload_returns201() throws Exception {
        String payload = """
                {
                  "flightNumber": "EK500",
                  "totalSeats": 300
                }
                """;

        mockMvc.perform(post("/api/flights")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.flightNumber").value("EK500"))
                .andExpect(jsonPath("$.totalSeats").value(300))
                .andExpect(jsonPath("$.availableSeats").value(300));
    }

    // -------------------------------------------------------------------------
    // GET /api/flights/{flightNumber}
    // -------------------------------------------------------------------------

    @Test
    void getFlight_withUnknownFlightNumber_returns404() throws Exception {
        mockMvc.perform(get("/api/flights/UNKNOWN"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Flight Not Found"));
    }
}
