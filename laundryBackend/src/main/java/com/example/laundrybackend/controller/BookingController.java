package com.example.laundrybackend.controller;

import com.example.laundrybackend.dto.BookingResponse;
import com.example.laundrybackend.model.Booking;
import com.example.laundrybackend.dto.BookingRequest;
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
            @RequestParam(required = false) Long laundryRoomId,
            Principal principal
    ) {
        String email = principal.getName();

        return bookingService.getBookingsForUsers(email,date, apartmentId, laundryRoomId);
    }

    @PostMapping
    public ResponseEntity<BookingResponse> createBooking(
            @RequestBody BookingRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {

         Booking savedBooking = bookingService.createBooking(
                 request.bookingDate(),
                 request.timeSlot(),
                 request.apartmentId(),
                 userDetails.getId(),
                 request.laundryRoomId()
        );

         return ResponseEntity.ok(BookingResponse.from(savedBooking, userDetails.getUser()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<BookingResponse> updateBooking(
            @PathVariable Long id,
            @RequestBody BookingRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {

        Booking updatedBooking = bookingService.updateBooking(
                id,
                request.bookingDate(),
                request.timeSlot(),
                userDetails.getUser()
        );

        return ResponseEntity.ok(BookingResponse.from(updatedBooking, userDetails.getUser()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteBooking(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {

        bookingService.deleteBooking(id, userDetails.getUser());
        return ResponseEntity.noContent().build();
    }
}
