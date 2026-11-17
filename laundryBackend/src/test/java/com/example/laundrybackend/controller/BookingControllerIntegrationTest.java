package com.example.laundrybackend.controller;

import com.example.laundrybackend.dto.BookingRequest;
import com.example.laundrybackend.model.*;
import com.example.laundrybackend.repository.ApartmentRepository;
import com.example.laundrybackend.repository.BookingRepository;
import com.example.laundrybackend.repository.LaundryRoomRepository;
import com.example.laundrybackend.repository.UserRepository;
import com.example.laundrybackend.service.BookingService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.TestExecutionEvent;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class BookingControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ApartmentRepository apartmentRepository;

    @Autowired
    private LaundryRoomRepository laundryRoomRepository;

    @Autowired
    private BookingService bookingService;

    private LaundryRoom defaultLaundryRoom;

    @BeforeEach
    void setUp() {
        Apartment apartment = new Apartment();
        apartment.setApartmentNumber("101");
        apartment = apartmentRepository.saveAndFlush(apartment);

        defaultLaundryRoom = new LaundryRoom();
        defaultLaundryRoom.setName("Laundry 1");
        defaultLaundryRoom.setActive(true);
        defaultLaundryRoom.setType(LaundryRoomType.ORDINARY);
        defaultLaundryRoom = laundryRoomRepository.saveAndFlush(defaultLaundryRoom);

        User user = new User();
        user.setName("Test User");
        user.setEmail("test@example.com");
        user.setPassword("encodedPassword");
        user.setUserType(UserType.RESIDENT);
        user.setApartment(apartment);
        userRepository.saveAndFlush(user);
    }

    @Test
    @WithUserDetails(value = "test@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldGetBookingsSuccessfully() throws Exception {
        mockMvc.perform(get("/api/bookings"))
                .andExpect(status().isOk());
    }

    @Test
    @WithUserDetails(value = "test@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldUpdateBookingSuccessfully() throws Exception {
        User testUser = userRepository.findByEmail("test@example.com").orElseThrow();

        Booking booking = new Booking();
        booking.setBookingDate(LocalDate.now().plusDays(3));
        booking.setTimeSlot("08:00-12:00");
        booking.setUser(testUser);
        booking.setApartment(testUser.getApartment());
        booking.setLaundryRoom(defaultLaundryRoom);
        booking = bookingRepository.saveAndFlush(booking);

        LocalDate newDate = LocalDate.now().plusDays(4);
        String newTimeSlot = "13:00-17:00";

        BookingRequest updateRequest = new BookingRequest(newDate, newTimeSlot, testUser.getApartment().getId(), defaultLaundryRoom.getId());

        mockMvc.perform(put("/api/bookings/{id}", booking.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk());

        Booking updatedBooking = bookingRepository.findById(booking.getId()).orElseThrow();
        org.assertj.core.api.Assertions.assertThat(updatedBooking.getTimeSlot()).isEqualTo("13:00-17:00");
    }

    @Test
    @WithUserDetails(value = "test@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldFailUpdateWhenBookingInThePast() throws Exception {
        User testUser = userRepository.findByEmail("test@example.com").orElseThrow();

        Booking booking = new Booking();
        booking.setBookingDate(LocalDate.now().plusDays(3));
        booking.setTimeSlot("08:00-12:00");
        booking.setUser(testUser);
        booking.setApartment(testUser.getApartment());
        booking.setLaundryRoom(defaultLaundryRoom);
        booking = bookingRepository.saveAndFlush(booking);

        LocalDate pastDate = LocalDate.now().minusDays(1);
        BookingRequest invalidRequest = new BookingRequest(pastDate, "08:00-12:00", testUser.getApartment().getId(), defaultLaundryRoom.getId());

        mockMvc.perform(put("/api/bookings/{id}", booking.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithUserDetails(value = "test@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldFailUpdateWhenTimeSlotIsAlreadyBooked() throws Exception {
        User testUser = userRepository.findByEmail("test@example.com").orElseThrow();
        LocalDate targetDate = LocalDate.now().plusDays(5);
        String targetTimeSlot = "14:00-16:00";

        Booking conflictingBooking = new Booking();
        conflictingBooking.setBookingDate(targetDate);
        conflictingBooking.setTimeSlot(targetTimeSlot);
        conflictingBooking.setUser(testUser);
        conflictingBooking.setApartment(testUser.getApartment());
        conflictingBooking.setLaundryRoom(defaultLaundryRoom);
        bookingRepository.saveAndFlush(conflictingBooking);

        Booking bookingToUpdate = new Booking();
        bookingToUpdate.setBookingDate(LocalDate.now().plusDays(6));
        bookingToUpdate.setTimeSlot("08:00-10:00");
        bookingToUpdate.setUser(testUser);
        bookingToUpdate.setApartment(testUser.getApartment());
        bookingToUpdate.setLaundryRoom(defaultLaundryRoom);
        bookingToUpdate = bookingRepository.saveAndFlush(bookingToUpdate);

        BookingRequest updateRequest = new BookingRequest(targetDate, targetTimeSlot, testUser.getApartment().getId(), defaultLaundryRoom.getId());

        mockMvc.perform(put("/api/bookings/{id}", bookingToUpdate.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isConflict());
    }

    @Test
    @WithUserDetails(value = "test@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldFailBookingWhenExceedingFourHours() throws Exception {
        User testUser = userRepository.findByEmail("test@example.com").orElseThrow();
        LocalDate futureDate = LocalDate.now().plusDays(2);

        BookingRequest request = new BookingRequest(futureDate, "08:00-13:00", testUser.getApartment().getId(), defaultLaundryRoom.getId());

        mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithUserDetails(value = "test@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldFailBookingOutsideOpeningHours() throws Exception {
        User testUser = userRepository.findByEmail("test@example.com").orElseThrow();
        LocalDate futureDate = LocalDate.now().plusDays(2);

        BookingRequest request = new BookingRequest(futureDate, "05:00-09:00", testUser.getApartment().getId(), defaultLaundryRoom.getId());

        mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());

    }

    @Test
    void shouldRemoveExpiredBookings() {
        User testUser = userRepository.findByEmail("test@example.com").orElseThrow();

        Booking expiredBooking = new Booking();
        expiredBooking.setBookingDate(LocalDate.now().minusDays(8));
        expiredBooking.setTimeSlot("08:00-12:00");
        expiredBooking.setUser(testUser);
        expiredBooking.setApartment(testUser.getApartment());
        expiredBooking.setLaundryRoom(defaultLaundryRoom);
        expiredBooking = bookingRepository.saveAndFlush(expiredBooking);

        bookingService.removeExpiredBookings();

        boolean exists = bookingRepository.existsById(expiredBooking.getId());
        org.assertj.core.api.Assertions.assertThat(exists).isFalse();
    }

    @Test
    @WithUserDetails(value = "test@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldCreateBookingViaApi() throws Exception {
        LocalDate futureDate = LocalDate.now().plusDays(2);
        BookingRequest request = new BookingRequest(futureDate, "08:00-12:00", 1L, defaultLaundryRoom.getId());

        mockMvc.perform(post("/api/bookings")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());
    }

    @Test
    @WithUserDetails(value = "test@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldDeleteBookingViaApi() throws Exception {
        User testUser = userRepository.findByEmail("test@example.com").orElseThrow();

        Booking booking = new Booking();
        booking.setBookingDate(LocalDate.now().plusDays(3));
        booking.setTimeSlot("08:00-12:00");
        booking.setUser(testUser);
        booking.setApartment(testUser.getApartment());
        booking.setLaundryRoom(defaultLaundryRoom);
        booking = bookingRepository.saveAndFlush(booking);

        mockMvc.perform(delete("/api/bookings/{id}", booking.getId()))
                .andExpect(status().isNoContent());

        boolean exists = bookingRepository.existsById(booking.getId());
        org.assertj.core.api.Assertions.assertThat(exists).isFalse();
    }

    @Test
    void shouldDenyBookingWhenUnauthenticated() throws Exception {
        LocalDate futureDate = LocalDate.now().plusDays(2);
        BookingRequest request = new BookingRequest(futureDate, "08:00-12:00", 1L, defaultLaundryRoom.getId());

        mockMvc.perform(post("/api/bookings")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldReturnUnauthorizedWhenNotLoggedIn() throws Exception {
        //tests that security stops if a user is missing @WithMockUser
        mockMvc.perform(get("/api/bookings"))
                .andExpect(status().isUnauthorized());
    }
}
