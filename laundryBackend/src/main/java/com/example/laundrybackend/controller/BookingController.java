package com.example.laundrybackend.controller;

import com.example.laundrybackend.dto.BookingResponse;
import com.example.laundrybackend.dto.BookingWatchRequest;
import com.example.laundrybackend.exception.ResourceNotFoundException;
import com.example.laundrybackend.model.Booking;
import com.example.laundrybackend.dto.BookingRequest;
import com.example.laundrybackend.model.User;
import com.example.laundrybackend.repository.UserRepository;
import com.example.laundrybackend.security.CustomUserDetails;
import com.example.laundrybackend.service.BookingService;
import com.example.laundrybackend.service.UserService;
import org.springframework.http.HttpStatus;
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
    private final UserRepository userRepository;

    public BookingController(BookingService bookingService, UserRepository userRepository) {
        this.bookingService = bookingService;
        this.userRepository = userRepository;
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

    @GetMapping("/history")
    public ResponseEntity<List<BookingResponse>> getBookingHistory(
            Principal principal,
            @RequestParam(required = false) LocalDate date) {

        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        List<BookingResponse> history = bookingService.getBookingHistoryForUsers(principal.getName(), date);
        return ResponseEntity.ok(history);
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

    @PostMapping("/watch")
    public ResponseEntity<String> watchBooking(@RequestBody BookingWatchRequest request,
                                               Principal principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated.");
        }

        User currentUser = userRepository.findByEmail(principal.getName())
                        .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + principal.getName()));

        bookingService.createBookingWatch(request, currentUser);
        return ResponseEntity.status(HttpStatus.CREATED).body("Successfully added to the watch list for this time slot.");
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
