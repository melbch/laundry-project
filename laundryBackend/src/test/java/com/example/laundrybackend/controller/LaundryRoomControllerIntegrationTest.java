package com.example.laundrybackend.controller;

import com.example.laundrybackend.dto.LaundryRoomRequest;
import com.example.laundrybackend.model.*;
import com.example.laundrybackend.repository.ApartmentRepository;
import com.example.laundrybackend.repository.LaundryRoomRepository;
import com.example.laundrybackend.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.TestExecutionEvent;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LaundryRoomControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private LaundryRoomRepository laundryRoomRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ApartmentRepository apartmentRepository;

    private LaundryRoom savedRoom;

    private User savedAdmin;

    @BeforeEach
    void setUp() {
        Apartment apartment = apartmentRepository.saveAndFlush(new Apartment("101"));

        User superAdmin = new User();
        superAdmin.setName("Super Admin");
        superAdmin.setEmail("superadmin@example.com");
        superAdmin.setPassword("encodedPassword");
        superAdmin.setUserType(UserType.RESIDENT);
        superAdmin.setBoardRole(BoardRole.SUPER_ADMIN);
        superAdmin.setApartment(apartment);
        userRepository.saveAndFlush(superAdmin);

        savedAdmin = new User();
        savedAdmin.setName("Regular Admin");
        savedAdmin.setEmail("admin@example.com");
        savedAdmin.setPassword("encodedPassword");
        savedAdmin.setUserType(UserType.RESIDENT);
        savedAdmin.setBoardRole(BoardRole.ADMIN);
        savedAdmin.setApartment(apartment);
        userRepository.saveAndFlush(savedAdmin);

        User resident = new User();
        resident.setName("Resident");
        resident.setEmail("resident@example.com");
        resident.setPassword("encodedPassword");
        resident.setUserType(UserType.RESIDENT);
        resident.setBoardRole(BoardRole.NONE);
        resident.setApartment(apartment);
        userRepository.saveAndFlush(resident);

        savedRoom = new LaundryRoom();
        savedRoom.setName("Laundry 1");
        savedRoom.setType(LaundryRoomType.ORDINARY);
        savedRoom.setActive(true);
        savedRoom = laundryRoomRepository.saveAndFlush(savedRoom);
    }

    @Test
    @WithUserDetails(value = "resident@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldGetRoomsSuccessfullyAsResident() throws Exception {
        mockMvc.perform(get("/api/laundry-rooms"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].name").value("Laundry 1"));
    }

    @Test
    @WithUserDetails(value = "superadmin@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldCreateRoomSuccessfullyAsSuperAdmin() throws Exception {
        LaundryRoomRequest request = new LaundryRoomRequest("Emergency Laundry", LaundryRoomType.EMERGENCY);

        mockMvc.perform(post("/api/laundry-rooms")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Emergency Laundry"));

        assertThat(laundryRoomRepository.findAll()).hasSize(2);
    }

    @Test
    @WithUserDetails(value = "resident@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldDenyCreateRoomAsResident() throws Exception {
        LaundryRoomRequest request = new LaundryRoomRequest("Illegal Room", LaundryRoomType.ORDINARY);

        mockMvc.perform(post("/api/laundry-rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithUserDetails(value = "admin@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldDenyCreateRoomAsRegularAdmin() throws Exception {
        LaundryRoomRequest request = new LaundryRoomRequest("Admin Room", LaundryRoomType.ORDINARY);

        mockMvc.perform(post("/api/laundry-rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithUserDetails(value = "superadmin@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldUpdateRoomStatusSuccessfully() throws Exception {
        mockMvc.perform(put("/api/laundry-rooms/{id}/status", savedRoom.getId())
                        .param("active", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    @WithUserDetails(value = "admin@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldUpdateRoomStatusAsRegularAdmin() throws Exception {
        mockMvc.perform(put("/api/laundry-rooms/{id}/status", savedRoom.getId())
                        .param("active", "false"))
                .andExpect(status().isOk());
    }

    @Test
    @WithUserDetails(value = "superadmin@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldDeleteRoomSuccessfullyAsSuperAdmin() throws Exception {
        mockMvc.perform(delete("/api/laundry-rooms/{id}", savedRoom.getId()))
                .andExpect(status().isNoContent());

        assertThat(laundryRoomRepository.existsById(savedRoom.getId())).isFalse();
    }

    @Test
    @WithUserDetails(value = "resident@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldDenyDeleteRoomAsResident() throws Exception {
        mockMvc.perform(delete("/api/laundry-rooms/{id}", savedRoom.getId()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithUserDetails(value = "admin@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldDenyDeleteRoomAsRegularAdmin() throws Exception {
        mockMvc.perform(delete("/api/laundry-rooms/{id}", savedRoom.getId()))
                .andExpect(status().isForbidden());
    }
}
