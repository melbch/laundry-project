package com.example.laundrybackend.config;

import com.example.laundrybackend.model.Apartment;
import com.example.laundrybackend.model.BoardRole;
import com.example.laundrybackend.model.User;
import com.example.laundrybackend.model.UserType;
import com.example.laundrybackend.repository.ApartmentRepository;
import com.example.laundrybackend.repository.UserRepository;
import com.example.laundrybackend.security.CustomUserDetails;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;

import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ApartmentRepository apartmentRepository;

    private Apartment ensureTestApartment() {
        Apartment apt = new Apartment();
        apt.setApartmentNumber("TEST-" + UUID.randomUUID().toString().substring(0, 6));
        return apartmentRepository.save(apt);
    }

    private User createTestUser(String prefix, BoardRole boardRole, Apartment apartment) {
        User user = new User();
        user.setName("Test User");
        user.setEmail(prefix + "-" + UUID.randomUUID() + "@test.local");
        user.setPassword("encoded-password");
        user.setUserType(UserType.RESIDENT);
        user.setBoardRole(boardRole);
        user.setParked(false);
        user.setApartment(apartment);
        return userRepository.save(user);
    }

    @AfterEach
    void cleanUp() {
        userRepository.findAll().stream()
                .filter(u -> u.getEmail() != null && u.getEmail().endsWith("@test.local"))
                .forEach(userRepository::delete);

        apartmentRepository.findAll().stream()
                .filter(a -> a.getApartmentNumber() != null && a.getApartmentNumber().startsWith("TEST-"))
                .forEach(apartmentRepository::delete);
    }

    @Test
    void unauthenticatedUser_ShouldBeUnauthorized_WhenAccessingAdminEndpoint() throws Exception {
        mockMvc.perform(get("/api/admin/users"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "resident@example.com", roles = {"RESIDENT"})
    void regularResident_ShouldBeForbidden_WhenAccessingAdminEndpoint() throws Exception {
        mockMvc.perform(get("/api/admin/users"))
                .andExpect(status().isForbidden()); // HTTP 403 expected
    }

    @Test
    void admin_ShouldBeForbidden_WhenChangingOwnBoardRole() throws Exception {
        Apartment apt = ensureTestApartment();
        User adminCaller = createTestUser("admin@example.com", BoardRole.ADMIN, apt);
        CustomUserDetails principal = new CustomUserDetails(adminCaller);

        String body = """
            {
              "boardRole": "NONE"
            }
            """;

        mockMvc.perform(put("/api/admin/users/{id}/board-role", adminCaller.getId())
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void admin_ShouldNotBeAllowed_WhenAssigningSuperAdminRole() throws Exception {
        Apartment apt = ensureTestApartment();
        User adminCaller = createTestUser("admin@example.com", BoardRole.ADMIN, apt);
        User targetUser = createTestUser("user@example.com", BoardRole.NONE, apt);
        CustomUserDetails principal = new CustomUserDetails(adminCaller);

        String body = """
            {
              "boardRole": "SUPER_ADMIN"
            }
            """;

        mockMvc.perform(put("/api/admin/users/{id}/board-role", targetUser.getId())
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void superAdmin_ShouldGetConflict_WhenRemovingLastSuperAdminRole() throws Exception {
        Apartment apt = ensureTestApartment();
        User lastSuperAdmin = createTestUser("superadmin@example.com", BoardRole.SUPER_ADMIN, apt);
        CustomUserDetails principal = new CustomUserDetails(lastSuperAdmin);

        String body = """
            {
              "boardRole": "ADMIN"
            }
            """;

        mockMvc.perform(put("/api/admin/users/{id}/board-role", lastSuperAdmin.getId())
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void superAdmin_ShouldGetConflict_WhenDeletingLastSuperAdmin() throws Exception {
        Apartment apt = ensureTestApartment();
        User lastSuperAdmin = createTestUser("superadmin@example.com", BoardRole.SUPER_ADMIN, apt);
        CustomUserDetails principal = new CustomUserDetails(lastSuperAdmin);

        mockMvc.perform(delete("/api/admin/users/{id}", lastSuperAdmin.getId())
                        .with(user(principal)))
                .andExpect(status().isConflict());
    }
}
