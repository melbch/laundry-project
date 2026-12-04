package com.example.laundrybackend.service;

import com.example.laundrybackend.exception.ResourceNotFoundException;
import com.example.laundrybackend.model.LaundryRoom;
import com.example.laundrybackend.model.LaundryRoomType;
import com.example.laundrybackend.repository.LaundryRoomRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LaundryRoomServiceTest {

    @Mock
    private LaundryRoomRepository laundryRoomRepository;

    @InjectMocks
    private LaundryRoomService laundryRoomService;

    private LaundryRoom laundryRoom;

    @BeforeEach
    void setUp() {
        laundryRoom = new LaundryRoom();
        laundryRoom.setId(1L);
        laundryRoom.setName("Laundry 1");
        laundryRoom.setType(LaundryRoomType.ORDINARY);
        laundryRoom.setActive(true);
    }

    @Test
    void shouldGetAllRoomsSuccessfully() {
        Sort expectedSort = Sort.by(Sort.Direction.ASC, "id");
        when(laundryRoomRepository.findAll(expectedSort)).thenReturn(List.of(laundryRoom));

        List<LaundryRoom> rooms = laundryRoomService.getAllRooms();

        assertThat(rooms).hasSize(1);
        assertThat(rooms.get(0).getName()).isEqualTo("Laundry 1");
        verify(laundryRoomRepository, times(1)).findAll(expectedSort);
    }

    @Test
    void shouldGetRoomByIdSuccessfully() {
        when(laundryRoomRepository.findById(1L)).thenReturn(Optional.of(laundryRoom));

        LaundryRoom found = laundryRoomService.getRoomById(1L);

        assertNotNull(found);
        assertEquals(1L, found.getId());
    }

    @Test
    void shouldThrowExceptionWhenRoomNotFoundById() {
        when(laundryRoomRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                laundryRoomService.getRoomById(99L)
        );
    }

    @Test
    void shouldCreateRoomSuccessfully() {
        when(laundryRoomRepository.save(any(LaundryRoom.class))).thenAnswer(inv -> inv.getArgument(0));

        LaundryRoom created = laundryRoomService.createRoom("Emergency Laundry", LaundryRoomType.EMERGENCY);

        assertNotNull(created);
        assertEquals("Emergency Laundry", created.getName());
        assertEquals(LaundryRoomType.EMERGENCY, created.getType());
        assertTrue(created.isActive());
        verify(laundryRoomRepository, times(1)).save(any(LaundryRoom.class));
    }

    @Test
    void shouldDeleteRoomSuccessfully() {
        when(laundryRoomRepository.findById(1L)).thenReturn(Optional.of(laundryRoom));
        doNothing().when(laundryRoomRepository).delete(laundryRoom);

        assertDoesNotThrow(() -> laundryRoomService.deleteRoom(1L));

        verify(laundryRoomRepository, times(1)).delete(laundryRoom);
    }

    @Test
    void shouldUpdateRoomStatusSuccessfully() {
        when(laundryRoomRepository.findById(1L)).thenReturn(Optional.of(laundryRoom));
        when(laundryRoomRepository.save(any(LaundryRoom.class))).thenAnswer(inv -> inv.getArgument(0));

        LaundryRoom updated = laundryRoomService.updateRoomStatus(1L, false);

        assertNotNull(updated);
        assertFalse(updated.isActive());
        verify(laundryRoomRepository, times(1)).save(laundryRoom);
    }
}
