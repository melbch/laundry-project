package com.example.laundrybackend.service;

import com.example.laundrybackend.exception.ResourceNotFoundException;
import com.example.laundrybackend.model.LaundryRoom;
import com.example.laundrybackend.model.LaundryRoomType;
import com.example.laundrybackend.repository.LaundryRoomRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class LaundryRoomService {

    private final LaundryRoomRepository laundryRoomRepository;

    public LaundryRoomService(LaundryRoomRepository laundryRoomRepository) {
        this.laundryRoomRepository = laundryRoomRepository;
    }

    public List<LaundryRoom> getAllRooms() {
        return laundryRoomRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));
    }

    public LaundryRoom getRoomById(Long id) {
        return laundryRoomRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Laundry room not found with id: " + id));
    }

    // only SUPER_ADMIN
    public LaundryRoom createRoom(String name, LaundryRoomType type) {
        LaundryRoom room = new LaundryRoom();
        room.setName(name);
        room.setType(type);
        room.setActive(true);
        return laundryRoomRepository.save(room);
    }

    //only SUPER_ADMIN
    public void deleteRoom(Long id) {
        LaundryRoom room = getRoomById(id);
        laundryRoomRepository.delete(room);
    }

    public LaundryRoom updateRoomStatus(Long id, boolean active) {
        LaundryRoom room = getRoomById(id);
        room.setActive(active);
        return laundryRoomRepository.save(room);
    }
}
