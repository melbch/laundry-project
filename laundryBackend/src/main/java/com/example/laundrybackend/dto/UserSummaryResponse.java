package com.example.laundrybackend.dto;

import com.example.laundrybackend.model.User;
import com.example.laundrybackend.model.UserType;

public record UserSummaryResponse(
        Long id,
        String name,
        String email,
        UserType userType
) {
    public static UserSummaryResponse from(User user) {
        return new UserSummaryResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getUserType()
        );
    }
}
