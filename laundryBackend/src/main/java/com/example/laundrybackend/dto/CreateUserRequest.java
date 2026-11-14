package com.example.laundrybackend.dto;

import com.example.laundrybackend.model.BoardRole;
import com.example.laundrybackend.model.UserType;

import java.time.LocalDate;

public record CreateUserRequest(
        String name,
        String email,
        String password,
        UserType userType,
        Long apartmentId,
        BoardRole boardRole,
        LocalDate leaseStartDate,
        LocalDate leaseEndDate
) {}
