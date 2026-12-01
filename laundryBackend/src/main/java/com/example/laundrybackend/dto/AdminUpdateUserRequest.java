package com.example.laundrybackend.dto;

import com.example.laundrybackend.model.BoardRole;
import com.example.laundrybackend.model.UserType;

import java.time.LocalDate;

public record AdminUpdateUserRequest (
        String name,
        String email,
        UserType userType,
        BoardRole boardRole,
        Long apartmentId,
        Boolean parked,
        LocalDate leaseStartDate,
        LocalDate leaseEndDate
) {
}
