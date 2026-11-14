package com.example.laundrybackend.dto;

import com.example.laundrybackend.model.BoardRole;
import com.example.laundrybackend.model.UserType;

import java.time.LocalDate;

public record UpdateUserRequest(
        String name,
        String email,
        UserType userType,
        BoardRole boardRole,
        Boolean parked,
        Long apartmentId,
        LocalDate leaseStartDate,
        LocalDate leaseEndDate
) {}
