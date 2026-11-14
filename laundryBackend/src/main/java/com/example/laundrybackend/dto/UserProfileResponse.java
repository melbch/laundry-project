package com.example.laundrybackend.dto;

import com.example.laundrybackend.model.BoardRole;
import com.example.laundrybackend.model.Booking;
import com.example.laundrybackend.model.User;
import com.example.laundrybackend.model.UserType;

import java.time.LocalDate;
import java.util.List;

public record UserProfileResponse(
        Long id,
        String name,
        String email,
        UserType userType,
        BoardRole boardRole,
        boolean parked,
        LocalDate leaseStartDate,
        LocalDate leaseEndDate,
        ApartmentResponse apartment,
        List<BookingResponse> bookings
) {
    public static UserProfileResponse from (User user, List<Booking> userBookings) {
        LocalDate historyLimit = LocalDate.now().minusDays(30);

        List<BookingResponse> bookingResponses = userBookings.stream()
                .filter(b -> !b.getBookingDate().isBefore(historyLimit))
                .map(b -> BookingResponse.from(b, user))
                .toList();

        return new UserProfileResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getUserType(),
                user.getBoardRole(),
                user.isParked(),
                user.getLeaseStartDate(),
                user.getLeaseEndDate(),
                user.getApartment() != null ? ApartmentResponse.from(user.getApartment()) : null,
                bookingResponses
        );
    }
}
