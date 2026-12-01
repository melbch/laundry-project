package com.example.laundrybackend.controller;

import com.example.laundrybackend.dto.LaundryRoomRequest;
import com.example.laundrybackend.dto.LaundryRoomResponse;
import com.example.laundrybackend.model.LaundryRoom;
import com.example.laundrybackend.model.LaundryRoomType;
import com.example.laundrybackend.service.LaundryRoomService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/laundry-rooms")
public class LaundryRoomController {

    private final LaundryRoomService laundryRoomService;

    private LaundryRoomController(LaundryRoomService laundryRoomService) {
        this.laundryRoomService = laundryRoomService;
    }

    @GetMapping
    public List<LaundryRoomResponse> getAllRooms() {
        return laundryRoomService.getAllRooms().stream()
                .map(LaundryRoomResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public ResponseEntity<LaundryRoomResponse> getRoomById(@PathVariable Long id) {
        LaundryRoom room = laundryRoomService.getRoomById(id);
        return ResponseEntity.ok(LaundryRoomResponse.from(room));
    }

    // Only SUPER_ADMIN
    @PostMapping
    public ResponseEntity<LaundryRoomResponse> createRoom(@RequestBody LaundryRoomRequest request) {
        LaundryRoomType resolvedType = request.type() != null
                ? request.type()
                : LaundryRoomType.ORDINARY;

        LaundryRoom createdRoom = laundryRoomService.createRoom(request.name().trim(), resolvedType);
        return ResponseEntity.ok(LaundryRoomResponse.from(createdRoom));
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<LaundryRoomResponse> updateRoomStatus(
            @PathVariable Long id,
            @RequestParam boolean active
    ) {
        LaundryRoom updatedRoom = laundryRoomService.updateRoomStatus(id, active);
        return ResponseEntity.ok(LaundryRoomResponse.from(updatedRoom));
    }

    //only SUPER_ADMIN
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteRoom(@PathVariable Long id) {
        laundryRoomService.deleteRoom(id);
        return ResponseEntity.noContent().build();
    }
}
