package com.example.laundrybackend.dto;

import com.example.laundrybackend.model.Apartment;
import com.example.laundrybackend.model.User;

import java.time.LocalDate;
import java.util.List;

public record ApartmentDetailResponse(
        Long id,
        String apartmentNumber,
        List<UserSummaryResponse> residents,
        List<BookingResponse> activeBookings
) {
    public static ApartmentDetailResponse from(Apartment apartment, User currentUser) {
        List<BookingResponse> activeBookings = apartment.getBookings().stream()
                .filter(b -> !b.getBookingDate().isBefore(LocalDate.now()))
                .map(b -> BookingResponse.from(b, currentUser))
                .toList();

        List<UserSummaryResponse> residents = apartment.getUsers().stream()
                .map(UserSummaryResponse::from)
                .toList();

        return new ApartmentDetailResponse(
                apartment.getId(),
                apartment.getApartmentNumber(),
                residents,
                activeBookings
        );
    }
}
