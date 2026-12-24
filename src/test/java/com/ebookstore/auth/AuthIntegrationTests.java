package com.ebookstore.auth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:auth_tests;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
@Transactional
class AuthIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldRegisterNewUser() throws Exception {
        register("john", "john@example.com", "password123")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("john"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void shouldNotRegisterSameUsernameTwice() throws Exception {
        register("john", "john@example.com", "password123");

        register("john", "other@example.com", "password123")
                .andExpect(status().isConflict());
    }

    @Test
    void shouldNotRegisterWithInvalidDetails() throws Exception {
        register("jo", "wrong-email", "123")
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldLoginWithCorrectPassword() throws Exception {
        register("john", "john@example.com", "password123");

        mockMvc.perform(post("/api/v1/auth/login").with(httpBasic("john", "password123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("john"));
    }

    @Test
    void shouldNotLoginWithWrongPassword() throws Exception {
        register("john", "john@example.com", "password123");

        mockMvc.perform(post("/api/v1/auth/login").with(httpBasic("john", "wrongpassword")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldNotLoginWithoutCredentials() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login"))
                .andExpect(status().isUnauthorized());
    }

    private ResultActions register(String username, String email, String password) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"email\":\"" + email
                        + "\",\"password\":\"" + password + "\"}"));
    }
}
