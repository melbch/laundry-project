package com.example.laundrybackend.controller;

import com.example.laundrybackend.dto.ApartmentRequest;
import com.example.laundrybackend.model.Apartment;
import com.example.laundrybackend.model.BoardRole;
import com.example.laundrybackend.model.User;
import com.example.laundrybackend.model.UserType;
import com.example.laundrybackend.repository.ApartmentRepository;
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
class ApartmentControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ApartmentRepository apartmentRepository;

    @Autowired
    private UserRepository userRepository;

    private Apartment savedApartment;

    @BeforeEach
    void setUp() {
        savedApartment = new Apartment("101");
        savedApartment = apartmentRepository.saveAndFlush(savedApartment);

        User superAdmin = new User();
        superAdmin.setName("Super Admin");
        superAdmin.setEmail("superadmin@example.com");
        superAdmin.setPassword("encodedPassword");
        superAdmin.setUserType(UserType.RESIDENT);
        superAdmin.setBoardRole(BoardRole.SUPER_ADMIN);
        superAdmin.setApartment(savedApartment);
        userRepository.saveAndFlush(superAdmin);

        User resident = new User();
        resident.setName("Regular Resident");
        resident.setEmail("resident@example.com");
        resident.setPassword("encodedPassword");
        resident.setUserType(UserType.RESIDENT);
        resident.setBoardRole(BoardRole.NONE);
        resident.setApartment(savedApartment);
        userRepository.saveAndFlush(resident);
    }

    @Test
    @WithUserDetails(value = "superadmin@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldGetAllApartmentsWhenAdmin() throws Exception {
        mockMvc.perform(get("/api/apartments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].apartmentNumber").value("101"));
    }

    @Test
    @WithUserDetails(value = "resident@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldDenyGetAllApartmentsWhenResident() throws Exception {
        mockMvc.perform(get("/api/apartments"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithUserDetails(value = "superadmin@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldGetApartmentByIdSuccessfully() throws Exception {
        mockMvc.perform(get("/api/apartments/{id}", savedApartment.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.apartmentNumber").value("101"));
    }

    @Test
    @WithUserDetails(value = "superadmin@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldCreateApartmentSuccessfully() throws Exception {
        ApartmentRequest request = new ApartmentRequest("202");

        mockMvc.perform(post("/api/apartments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.apartmentNumber").value("202"));

        assertThat(apartmentRepository.existsByApartmentNumber("202")).isTrue();
    }

    @Test
    @WithUserDetails(value = "superadmin@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldUpdateApartmentSuccessfully() throws Exception {
        ApartmentRequest request = new ApartmentRequest("102-B");

        mockMvc.perform(put("/api/apartments/{id}", savedApartment.getId())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.apartmentNumber").value("102-B"));
    }

    @Test
    @WithUserDetails(value = "superadmin@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldDeleteApartmentSuccessfully() throws Exception {
        Apartment emptyApartment = apartmentRepository.saveAndFlush(new Apartment("999"));

        mockMvc.perform(delete("/api/apartments/{id}", emptyApartment.getId()))
                .andExpect(status().isNoContent());

        assertThat(apartmentRepository.existsById(emptyApartment.getId())).isFalse();
    }

    @Test
    void shouldReturnUnauthorizedWhenNotLoggedIn() throws Exception {
        mockMvc.perform(get("/api/apartments"))
                .andExpect(status().isUnauthorized());
    }

}
