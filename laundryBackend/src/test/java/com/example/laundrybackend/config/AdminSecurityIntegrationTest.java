package com.example.laundrybackend.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AdminSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void unauthenticatedUser_ShouldBeUnauthorized_WhenAccessingAdminEndpoint() throws Exception {
        mockMvc.perform(get("/api/admin/test"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "resident@example.com", roles = {"RESIDENT"})
    void regularResident_ShouldBeForbidden_WhenAccessingAdminEndpoint() throws Exception {
        mockMvc.perform(get("/api/admin/test"))
                .andExpect(status().isForbidden()); // HTTP 403 expected
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
    void adminUser_ShouldBeAllowed_WhenAccessingAdminEndpoint() throws Exception {
        mockMvc.perform(get("/api/admin/test"))
                .andExpect(status().isOk()); // HTTP 200 expected
    }

    @Test
    @WithMockUser(username = "superadmin@example.com", roles = {"SUPER_ADMIN"})
    void superAdminUser_ShouldBeAllowed_WhenAccessingAdminEndpoint() throws Exception {
        mockMvc.perform(get("/api/admin/test"))
                .andExpect(status().isOk()); // HTTP 200 expected
    }
}
