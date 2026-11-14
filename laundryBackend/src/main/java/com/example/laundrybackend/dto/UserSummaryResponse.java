package com.example.laundrybackend.dto;

import com.example.laundrybackend.model.User;
import com.example.laundrybackend.model.UserType;

import java.time.LocalDate;

public record UserSummaryResponse(
        Long id,
        String name,
        String email,
        UserType userType,
        boolean parked,
        LocalDate leaseStartDate,
        LocalDate leaseEndDate
) {
    public static UserSummaryResponse from(User user) {
        return new UserSummaryResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getUserType(),
                user.isParked(),
                user.getLeaseStartDate(),
                user.getLeaseEndDate()
        );
    }
}
