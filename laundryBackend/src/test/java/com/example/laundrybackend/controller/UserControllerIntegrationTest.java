package com.example.laundrybackend.controller;

import com.example.laundrybackend.dto.CreateUserRequest;
import com.example.laundrybackend.dto.UpdateUserRequest;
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
class UserControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ApartmentRepository apartmentRepository;

    private Apartment savedApartment;
    private User savedAdmin;
    private User savedRegularUser;

    @BeforeEach
    void setUp() {
        savedApartment = new Apartment("101");
        savedApartment = apartmentRepository.saveAndFlush(savedApartment);

        savedAdmin = new User();
        savedAdmin.setName("Admin User");
        savedAdmin.setEmail("admin@example.com");
        savedAdmin.setPassword("encodedPassword");
        savedAdmin.setUserType(UserType.RESIDENT);
        savedAdmin.setBoardRole(BoardRole.SUPER_ADMIN);
        savedAdmin.setApartment(savedApartment);
        userRepository.saveAndFlush(savedAdmin);

        savedRegularUser = new User();
        savedRegularUser.setName("Regular User");
        savedRegularUser.setEmail("user@example.com");
        savedRegularUser.setPassword("encodedPassword");
        savedRegularUser.setUserType(UserType.RESIDENT);
        savedRegularUser.setBoardRole(BoardRole.NONE);
        savedRegularUser.setApartment(savedApartment);
        userRepository.saveAndFlush(savedRegularUser);
    }

    @Test
    @WithUserDetails(value = "user@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldGetOwnProfileSuccessfully() throws Exception {
        mockMvc.perform(get("/api/users/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("user@example.com"));
    }

    @Test
    @WithUserDetails(value = "admin@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldGetAllUsersWhenAdmin() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    @WithUserDetails(value = "user@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldDenyGetAllUsersWhenNotAdmin() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithUserDetails(value = "admin@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldCreateUserSuccessfully() throws Exception {
        CreateUserRequest request = new CreateUserRequest(
                "Brand New",
                "brandnew@example.com",
                "password123",
                UserType.RESIDENT,
                savedApartment.getId(),
                BoardRole.NONE,
                null,
                null
        );

        mockMvc.perform(post("/api/users")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("brandnew@example.com"));

        assertThat(userRepository.findByEmail("brandnew@example.com")).isPresent();
    }

    @Test
    @WithUserDetails(value = "admin@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldUpdateUserSuccessfully() throws Exception {
        UpdateUserRequest request = new UpdateUserRequest(
                "Updated Name",
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );

        mockMvc.perform(put("/api/users/{id}", savedRegularUser.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Name"));
    }

    @Test
    @WithUserDetails(value = "admin@example.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldDeleteUserSuccessfully() throws Exception {
        mockMvc.perform(delete("/api/users/{id}", savedRegularUser.getId()))
                .andExpect(status().isNoContent());

        User deleted = userRepository.findById(savedRegularUser.getId()).orElseThrow();
        assertThat(deleted.getName()).isEqualTo("Previous resident");
    }

    @Test
    void shouldReturnUnauthorizedWhenNotLoggedIn() throws Exception {
        mockMvc.perform(get("/api/users/profile"))
                .andExpect(status().isUnauthorized());
    }
}
