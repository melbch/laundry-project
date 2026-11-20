package com.example.laundrybackend.dto;

import java.time.LocalDate;

public record BookingWatchResponse(
        Long id,
        Long laundryRoomId,
        String laundryRoomName,
        LocalDate bookingDate,
        String timeSlot
) {}
