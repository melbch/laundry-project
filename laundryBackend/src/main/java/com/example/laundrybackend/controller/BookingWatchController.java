package com.example.laundrybackend.controller;

import com.example.laundrybackend.dto.BookingWatchRequest;
import com.example.laundrybackend.dto.BookingWatchResponse;
import com.example.laundrybackend.model.BookingWatch;
import com.example.laundrybackend.model.User;
import com.example.laundrybackend.repository.UserRepository;
import com.example.laundrybackend.security.CustomUserDetails;
import com.example.laundrybackend.service.BookingService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/watches")
public class BookingWatchController {

    private final BookingService bookingService;

    public BookingWatchController(BookingService bookingService, UserRepository userRepository) {
        this.bookingService = bookingService;
    }

    @PostMapping
    public ResponseEntity<BookingWatchResponse> createWatch(
            @RequestBody BookingWatchRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails
            ) {
        User currentUser = userDetails.getUser();
        BookingWatch created = bookingService.createBookingWatch(request, currentUser);
        return ResponseEntity.status(HttpStatus.CREATED).body(bookingService.toWatchResponse(created));
    }

    @GetMapping
    public ResponseEntity<List<BookingWatchResponse>> getMyWatches(
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        User currentUser = userDetails.getUser();
        List<BookingWatchResponse> watches = bookingService.getWatchesForUser(currentUser);
        return ResponseEntity.ok(watches);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteWatch(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        User currentUser = userDetails.getUser();
        bookingService.deleteBookingWatch(id, currentUser);
        return ResponseEntity.noContent().build();
    }
}
