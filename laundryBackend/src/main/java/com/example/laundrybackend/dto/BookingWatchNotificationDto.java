package com.example.laundrybackend.dto;

import java.time.LocalDate;

public record BookingWatchNotificationDto(
        Long laundryRoomId,
        LocalDate bookingDate,
        String timeSlot,
        String message
) {}
