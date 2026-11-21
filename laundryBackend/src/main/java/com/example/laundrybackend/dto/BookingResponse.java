package com.example.laundrybackend.dto;

import com.example.laundrybackend.model.Booking;
import com.example.laundrybackend.model.User;
import com.example.laundrybackend.model.UserType;

import java.time.LocalDate;

public record BookingResponse(
        Long id,
        LocalDate bookingDate,
        String timeSlot,
        Long apartmentId,
        String apartmentNumber,
        Long userId,
        String userName,
        String userType,
        boolean isBookedByMeOrHousehold,
        Long laundryRoomId,
        String laundryRoomName,
        String laundryRoomType
) {
    //helper method to transform Booking entity to DTO
    public static BookingResponse from(Booking booking, User viewer) {
        boolean isAdmin = viewer.isAdmin();
        boolean isMyBooking = booking.getUser().getId().equals(viewer.getId());

        boolean isSameHousehold = booking.getApartment().getId().equals(viewer.getApartment().getId())
                && booking.getUser().getUserType() != UserType.SUBTENANT
                && viewer.getUserType() != UserType.SUBTENANT;

        boolean isBookedByMeOrHousehold = isMyBooking || isSameHousehold;
        boolean showDetails = isAdmin || isBookedByMeOrHousehold;

        return new BookingResponse(
                booking.getId(),
                booking.getBookingDate(),
                booking.getTimeSlot(),
                showDetails ? booking.getApartment().getId() : null,
                showDetails ? booking.getApartment().getApartmentNumber() : "---",
                showDetails ? booking.getUser().getId() : null,
                showDetails ? booking.getUser().getName() : "Occupied",
                showDetails ? booking.getUser().getUserType().name(): null,
                isBookedByMeOrHousehold,
                booking.getLaundryRoom().getId(),
                booking.getLaundryRoom().getName(),
                booking.getLaundryRoom().getType().name()
        );
    }
}
