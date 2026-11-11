package com.example.laundrybackend.controller;

import com.example.laundrybackend.dto.BookingResponse;
import com.example.laundrybackend.model.Booking;
import com.example.laundrybackend.security.CustomUserDetails;
import com.example.laundrybackend.service.BookingService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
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
    public List<BookingResponse> getBookings(
            @RequestParam(required = false) LocalDate date,
            @RequestParam(required = false) Long apartmentId,
            Principal principal
    ) {
        String email = principal.getName();
        List<Booking> bookings = bookingService.getBookingsForUsers(email, date, apartmentId);

        return bookings.stream()
                .map(BookingResponse::from)
                .toList();
    }

    @PostMapping
    public ResponseEntity<BookingResponse> createBooking(
            @RequestBody BookingRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {

         Booking savedBooking = bookingService.createBooking(
                    request.bookingDate(),
                    request.timeSlot(),
                    request.apartmentId(),
                    userDetails.getId()
        );

         return ResponseEntity.ok(BookingResponse.from(savedBooking));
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

    public record BookingRequest(LocalDate bookingDate, String timeSlot, Long apartmentId) {}
}
