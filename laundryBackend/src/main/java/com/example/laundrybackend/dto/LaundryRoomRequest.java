package com.example.laundrybackend.dto;

import com.example.laundrybackend.model.LaundryRoomType;

public record LaundryRoomRequest(
        String name,
        LaundryRoomType type
) {
}
