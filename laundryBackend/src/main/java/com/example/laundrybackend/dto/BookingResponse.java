package com.example.laundrybackend.dto;

import com.example.laundrybackend.model.Booking;
import java.time.LocalDate;

public record BookingResponse(
        Long id,
        LocalDate bookingDate,
        String timeSlot,
        Long apartmentId,
        String apartmentNumber,
        Long userId,
        String userName,
        String userType
) {
    //helper method to transform Booking entity to DTO
    public static BookingResponse from(Booking booking) {
        return new BookingResponse(
                booking.getId(),
                booking.getBookingDate(),
                booking.getTimeSlot(),
                booking.getApartment().getId(),
                booking.getApartment().getApartmentNumber(),
                booking.getUser().getId(),
                booking.getUser().getName(),
                booking.getUser().getUserType().name()
        );
    }
}
