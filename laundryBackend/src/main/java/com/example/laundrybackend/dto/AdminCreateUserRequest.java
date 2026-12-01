package com.example.laundrybackend.dto;

import com.example.laundrybackend.model.BoardRole;
import com.example.laundrybackend.model.UserType;

import java.time.LocalDate;

public record AdminCreateUserRequest(
        String name,
        String email,
        String password,
        UserType userType,
        BoardRole boardRole,
        Long apartmentId,
        Boolean parked,
        LocalDate leaseStartDate,
        LocalDate leaseEndDate
) {
}
