package com.example.laundrybackend.dto;

import com.example.laundrybackend.model.Apartment;

public record ApartmentResponse(
        Long id,
        String apartmentNumber
) {
    //helper method to transform Apartment entity to DTO
    public static ApartmentResponse from(Apartment apartment) {
        return new ApartmentResponse(
                apartment.getId(),
                apartment.getApartmentNumber()
        );
    }
}
