package com.example.laundrybackend.dto;

import java.time.LocalDate;

public record BookingRequest(
    LocalDate bookingDate,
    String timeSlot,
    Long apartmentId,
    Long laundryRoomId
) {}
