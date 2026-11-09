package com.example.laundrybackend.controller;

import com.example.laundrybackend.model.Booking;
import com.example.laundrybackend.service.BookingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @GetMapping
    public List<Booking> getBookings(
            @RequestParam(required = false) LocalDate date,
            @RequestParam(required = false) Long apartmentId) {
        return bookingService.getBookings(date, apartmentId);
    }

    @PostMapping
    public Booking createBooking(@RequestBody BookingRequest request) {
        return bookingService.createBooking(
                    request.bookingDate(),
                    request.timeSlot(),
                    request.apartmentId(),
                    request.userId()
        );
    }

    @PutMapping("/{id}")
    public Booking updateBooking(@PathVariable Long id, @RequestBody BookingRequest request) {
        return bookingService.updateBooking(
                id,
                request.bookingDate(),
                request.timeSlot()
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteBooking(@PathVariable Long id) {
        bookingService.deleteBooking(id);
        return ResponseEntity.noContent().build();
    }

    public record BookingRequest(LocalDate bookingDate, String timeSlot, Long apartmentId, Long userId) {}
}
