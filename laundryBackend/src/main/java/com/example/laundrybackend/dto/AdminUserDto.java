package com.example.laundrybackend.dto;

import com.example.laundrybackend.model.BoardRole;
import com.example.laundrybackend.model.User;
import com.example.laundrybackend.model.UserType;

import java.time.LocalDate;

public record AdminUserDto(
        Long id,
        String name,
        String email,
        UserType userType,
        BoardRole boardRole,
        boolean parked,
        Long apartmentId,
        String apartmentNumber,
        LocalDate leaseStartDate,
        LocalDate leaseEndDate
) {
    public static AdminUserDto from(User user) {
        Long aptId = user.getApartment() != null ? user.getApartment().getId() : null;
        String aptNumber = user.getApartment() != null ? user.getApartment().getApartmentNumber() : null;

        return new AdminUserDto(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getUserType(),
                user.getBoardRole(),
                user.isParked(),
                user.getApartment() != null ? user.getApartment().getId() : null,
                user.getApartment() != null ? user.getApartment().getApartmentNumber() : null,
                user.getLeaseStartDate(),
                user.getLeaseEndDate()
        );
    }
}
