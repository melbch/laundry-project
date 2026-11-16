package com.example.laundrybackend.dto;

import com.example.laundrybackend.model.LaundryRoom;
import com.example.laundrybackend.model.LaundryRoomType;

public record LaundryRoomResponse(
        Long id,
        String name,
        LaundryRoomType type,
        boolean active
) {
    public static LaundryRoomResponse from(LaundryRoom room) {
        return new LaundryRoomResponse(
                room.getId(),
                room.getName(),
                room.getType(),
                room.isActive()
        );
    }
}
