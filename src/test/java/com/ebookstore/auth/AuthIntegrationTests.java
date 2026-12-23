package com.ebookstore.auth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:auth_integration_tests;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.admin.username="
})
@AutoConfigureMockMvc
@Import(AuthIntegrationTests.ProtectedEndpoint.class)
@Transactional
class AuthIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void registrationPersistsUserWithEncodedPassword() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration("developer", "developer@example.com", "password123")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.username").value("developer"))
                .andExpect(jsonPath("$.email").value("developer@example.com"))
                .andExpect(jsonPath("$.password").doesNotExist());

        List<Map<String, Object>> users = jdbcTemplate.queryForList(
                "select username, email, password from users where username = ?", "developer");
        assertThat(users).hasSize(1);
        assertThat(users.getFirst().get("EMAIL")).isEqualTo("developer@example.com");
        assertThat(users.getFirst().get("USERNAME")).isEqualTo("developer");
        String storedPassword = (String) users.getFirst().get("PASSWORD");
        assertThat(storedPassword).isNotEqualTo("password123");
        assertThat(passwordEncoder.matches("password123", storedPassword)).isTrue();
    }

    @Test
    void registrationRejectsDuplicateUsername() throws Exception {
        insertUser("developer", "original@example.com", true);

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration("developer", "another@example.com", "password123")))
                .andExpect(status().isConflict());
        assertThat(jdbcTemplate.queryForObject("select count(*) from users", Integer.class)).isEqualTo(1);
    }

    @Test
    void registrationRejectsDuplicateEmail() throws Exception {
        insertUser("original", "developer@example.com", true);

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration("another", "developer@example.com", "password123")))
                .andExpect(status().isConflict());
        assertThat(jdbcTemplate.queryForObject("select count(*) from users", Integer.class)).isEqualTo(1);
    }

    @Test
    void registrationRejectsMissingFields() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.username").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
        assertThat(jdbcTemplate.queryForObject("select count(*) from users", Integer.class)).isZero();
    }

    @Test
    void registrationRejectsInvalidFields() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration("ab", "not-an-email", "short")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.username").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
        assertThat(jdbcTemplate.queryForObject("select count(*) from users", Integer.class)).isZero();
    }

    @Test
    void existingUserCanAuthenticateWithHttpBasic() throws Exception {
        insertUser("developer", "developer@example.com", true);

        mockMvc.perform(get("/api/test/protected").with(httpBasic("developer", "password123")))
                .andExpect(status().isOk());
    }

    @Test
    void newlyRegisteredUserCanAuthenticateWithHttpBasic() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration("developer", "developer@example.com", "password123")))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/test/protected").with(httpBasic("developer", "password123")))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/auth/login").with(httpBasic("developer", "password123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("developer"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        insertUser("developer", "developer@example.com", true);

        mockMvc.perform(get("/api/test/protected").with(httpBasic("developer", "wrong-password")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unknownUserIsRejected() throws Exception {
        mockMvc.perform(get("/api/test/protected").with(httpBasic("unknown", "password123")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void disabledUserIsRejected() throws Exception {
        insertUser("developer", "developer@example.com", false);

        mockMvc.perform(get("/api/test/protected").with(httpBasic("developer", "password123")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpointRejectsAnonymousRequest() throws Exception {
        mockMvc.perform(get("/api/test/protected"))
                .andExpect(status().isUnauthorized());
    }

    private void insertUser(String username, String email, boolean enabled) {
        jdbcTemplate.update(
                "insert into users (username, email, password, enabled, created_at) values (?, ?, ?, ?, current_timestamp)",
                username, email, passwordEncoder.encode("password123"), enabled);
    }

    private String registration(String username, String email, String password) {
        return """
                {"username":"%s","email":"%s","password":"%s"}
                """.formatted(username, email, password);
    }

    @RestController
    static class ProtectedEndpoint {
        @GetMapping("/api/test/protected")
        String protectedResource() {
            return "authenticated";
        }
    }
}
