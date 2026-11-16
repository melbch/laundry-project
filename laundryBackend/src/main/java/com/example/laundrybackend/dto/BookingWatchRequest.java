package com.example.laundrybackend.dto;

import java.time.LocalDate;

public record BookingWatchRequest(
        Long laundryRoomId,
        LocalDate bookingDate,
        String timeSlot
) {}
