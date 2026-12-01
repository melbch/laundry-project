package com.example.laundrybackend.dto;

import com.example.laundrybackend.model.Apartment;
import com.example.laundrybackend.model.User;
import com.example.laundrybackend.model.UserType;

import java.time.LocalDate;
import java.util.List;

public record ApartmentResponse(
        Long id,
        String apartmentNumber,
        int residentsCount,
        int subtenantsCount,
        int parkedCount,
        boolean hasActiveOrUpcomingBookings
) {
    //helper method to transform Apartment entity to DTO
    public static ApartmentResponse from(Apartment apartment) {
        List<User> users = apartment.getUsers() != null ? apartment.getUsers() : List.of();

        int residentsCount = users.size();
        int parkedCount = (int) users.stream().filter(User::isParked).count();
        int subtenantsCount = (int) users.stream().filter(u -> u.getUserType() == UserType.SUBTENANT).count();

        boolean hasActiveBooking = apartment.getBookings() != null && apartment.getBookings().stream()
                .anyMatch(b -> b.getBookingDate() != null && !b.getBookingDate().isBefore(LocalDate.now()));

        return new ApartmentResponse(
                apartment.getId(),
                apartment.getApartmentNumber(),
                residentsCount,
                subtenantsCount,
                parkedCount,
                hasActiveBooking
        );
    }
}
