package com.ebookstore.book;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:book_tests;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
@Transactional
class BookIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Long bookId;

    @BeforeEach
    void setUp() {
        // remove the sample books added by data.sql
        jdbcTemplate.update("delete from books");

        jdbcTemplate.update("""
                insert into books (title, author, category, price, active, created_at, total_quantity, available_quantity)
                values ('Clean Code', 'Robert Martin', 'Programming', 10.00, true, current_timestamp, 5, 5)
                """);
        bookId = jdbcTemplate.queryForObject("select id from books", Long.class);
    }

    @Test
    void shouldListBooks() throws Exception {
        mockMvc.perform(get("/api/v1/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Clean Code"));
    }

    @Test
    void shouldSearchBookByAuthor() throws Exception {
        mockMvc.perform(get("/api/v1/books/search").param("keyword", "martin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Clean Code"));
    }

    @Test
    void shouldAllowAdminToAddBook() throws Exception {
        mockMvc.perform(post("/api/v1/admin/books")
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Refactoring","author":"Martin Fowler","category":"Programming",
                                 "price":20.00,"totalQuantity":3}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Refactoring"));
    }

    @Test
    void shouldAllowAdminToUpdateBook() throws Exception {
        mockMvc.perform(put("/api/v1/admin/books/" + bookId)
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Clean Coder","author":"Robert Martin","category":"Programming",
                                 "price":15.00}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Clean Coder"));
    }

    @Test
    void shouldHideBookAfterAdminDeletesIt() throws Exception {
        mockMvc.perform(delete("/api/v1/admin/books/" + bookId).with(user("admin").roles("ADMIN")))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/books/" + bookId))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldNotAllowCustomerToDeleteBook() throws Exception {
        mockMvc.perform(delete("/api/v1/admin/books/" + bookId).with(user("john").roles("CUSTOMER")))
                .andExpect(status().isForbidden());
    }
}
