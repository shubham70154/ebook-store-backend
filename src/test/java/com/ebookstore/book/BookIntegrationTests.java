package com.ebookstore.book;

import com.ebookstore.book.dto.request.BookRequestDto;
import com.ebookstore.book.dto.request.CreateBookRequestDto;
import com.ebookstore.book.dto.response.BookResponseDto;
import com.ebookstore.book.service.BookService;
import com.ebookstore.exception.ResourceNotFoundException;
import jakarta.persistence.EntityManager;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:book_integration_tests;DB_CLOSE_DELAY=-1",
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

    @Autowired
    private BookService bookService;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private Validator validator;

    // data.sql seeds sample books; the test transaction rolls this delete back
    @BeforeEach
    void removeSampleBooks() {
        jdbcTemplate.update("delete from books");
    }

    @Test
    void listingBooksReturnsOnlyActiveBooksNewestFirst() throws Exception {
        insertBook("Older Book", "First Author", "History", true, "2024-01-01 10:00:00");
        insertBook("Hidden Book", "Hidden Author", "History", false, "2024-01-03 10:00:00");
        insertBook("Newer Book", "Second Author", "Fiction", true, "2024-01-02 10:00:00");

        mockMvc.perform(get("/api/v1/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].title").value("Newer Book"))
                .andExpect(jsonPath("$.content[1].title").value("Older Book"));
    }

    @Test
    void listingBooksReturnsAnEmptyArrayWhenNoneAreActive() throws Exception {
        insertBook("Hidden Book", "Author", "Fiction", false, "2024-01-01 10:00:00");

        mockMvc.perform(get("/api/v1/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    void listingAndSearchHonorPagination() throws Exception {
        insertBook("First", "Author", "Fiction", true, "2024-01-01 10:00:00");
        insertBook("Second", "Author", "Fiction", true, "2024-01-02 10:00:00");
        insertBook("Third", "Author", "Fiction", true, "2024-01-03 10:00:00");

        mockMvc.perform(get("/api/v1/books").param("page", "1").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Second"));
        mockMvc.perform(get("/api/v1/books/search").param("keyword", "Author")
                        .param("page", "1").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Second"));
    }

    @Test
    void excessivePageSizeIsCapped() throws Exception {
        mockMvc.perform(get("/api/v1/books").param("size", "101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100));
        mockMvc.perform(get("/api/v1/books/search").param("size", "101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100));
    }

    @ParameterizedTest
    @CsvSource({
            "/api/v1/books, page, -1",
            "/api/v1/books, size, 0",
            "/api/v1/books/search, page, -1",
            "/api/v1/books/search, size, 0"
    })
    void invalidPaginationIsRejected(String path, String parameter, String value) throws Exception {
        mockMvc.perform(get(path).param(parameter, value))
                .andExpect(status().isBadRequest());
    }

    @Test
    void gettingAnActiveBookReturnsItsDetails() throws Exception {
        long id = insertBook("Book Title", "Book Author", "Fiction", true, "2024-01-01 10:00:00");

        mockMvc.perform(get("/api/v1/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Book Title"))
                .andExpect(jsonPath("$.author").value("Book Author"))
                .andExpect(jsonPath("$.category").value("Fiction"))
                .andExpect(jsonPath("$.price").value(12.50))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void gettingAnInactiveOrMissingBookReturnsNotFound() throws Exception {
        long inactiveId = insertBook("Hidden Book", "Author", "Fiction", false, "2024-01-01 10:00:00");

        mockMvc.perform(get("/api/v1/books/{id}", inactiveId))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/books/{id}", inactiveId + 1000))
                .andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"voyage", "aDA", "scIenCe"})
    void searchMatchesTitleAuthorAndCategoryIgnoringCase(String keyword) throws Exception {
        insertBook("Voyage Home", "Ada Writer", "Science", true, "2024-01-01 10:00:00");
        insertBook("Other Book", "Other Author", "Fiction", true, "2024-01-02 10:00:00");
        insertBook("Voyage Hidden", "Ada Writer", "Science", false, "2024-01-03 10:00:00");

        mockMvc.perform(get("/api/v1/books/search").param("keyword", "  " + keyword + "  "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Voyage Home"));
    }

    @Test
    void blankSearchReturnsAllActiveBooks() throws Exception {
        insertBook("First", "Author", "Fiction", true, "2024-01-01 10:00:00");
        insertBook("Second", "Author", "Fiction", true, "2024-01-02 10:00:00");
        insertBook("Hidden", "Author", "Fiction", false, "2024-01-03 10:00:00");

        mockMvc.perform(get("/api/v1/books/search").param("keyword", "   "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[*].title", containsInAnyOrder("First", "Second")));
    }

    @Test
    void searchWithNoMatchesReturnsAnEmptyArray() throws Exception {
        insertBook("Book", "Author", "Fiction", true, "2024-01-01 10:00:00");

        mockMvc.perform(get("/api/v1/books/search").param("keyword", "unmatched"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    void createBookPersistsAnActiveBook() {
        CreateBookRequestDto request = new CreateBookRequestDto();
        request.setTitle("  New Book  ");
        request.setAuthor("  An Author  ");
        request.setCategory("  Fiction  ");
        request.setPrice(new BigDecimal("19.99"));
        request.setTotalQuantity(3);
        request.setDescription("A description");
        request.setCoverImageUrl("https://example.com/cover.jpg");

        BookResponseDto created = bookService.createBook(request);
        entityManager.flush();
        entityManager.clear();

        assertThat(created.id()).isNotNull();
        assertThat(created.title()).isEqualTo("New Book");
        assertThat(created.author()).isEqualTo("An Author");
        assertThat(created.category()).isEqualTo("Fiction");
        assertThat(created.active()).isTrue();
        assertThat(created.totalQuantity()).isEqualTo(3);
        assertThat(created.availableQuantity()).isEqualTo(3);
        assertThat(bookService.getBookById(created.id()))
                .satisfies(book -> {
                    assertThat(book.description()).isEqualTo("A description");
                    assertThat(book.price()).isEqualByComparingTo("19.99");
                    assertThat(book.coverImageUrl()).isEqualTo("https://example.com/cover.jpg");
                });
    }

    @Test
    void updateBookPersistsChangedDetails() {
        long id = insertBook("Old Title", "Old Author", "Old Category", true, "2024-01-01 10:00:00");
        BookRequestDto request = request("  New Title  ", "  New Author  ", "  New Category  ", "25.75");
        request.setDescription("Updated description");
        request.setCoverImageUrl("https://example.com/new.jpg");

        bookService.updateBook(id, request);
        entityManager.flush();
        entityManager.clear();

        BookResponseDto updated = bookService.getBookById(id);
        assertThat(updated.title()).isEqualTo("New Title");
        assertThat(updated.author()).isEqualTo("New Author");
        assertThat(updated.category()).isEqualTo("New Category");
        assertThat(updated.price()).isEqualByComparingTo("25.75");
        assertThat(updated.description()).isEqualTo("Updated description");
        assertThat(updated.coverImageUrl()).isEqualTo("https://example.com/new.jpg");
    }

    @Test
    void deactivatingABookHidesItFromPublicReads() throws Exception {
        long id = insertBook("Book", "Author", "Fiction", true, "2024-01-01 10:00:00");

        bookService.deactivateBook(id);
        entityManager.flush();
        entityManager.clear();

        assertThat(jdbcTemplate.queryForObject("select active from books where id = ?", Boolean.class, id))
                .isFalse();
        mockMvc.perform(get("/api/v1/books/{id}", id)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/books")).andExpect(jsonPath("$.content.length()").value(0));
        mockMvc.perform(get("/api/v1/books/search").param("keyword", "Book"))
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    void updatingOrDeactivatingAMissingBookFails() {
        BookRequestDto request = request("Book", "Author", "Fiction", "12.50");

        assertThatThrownBy(() -> bookService.updateBook(999999L, request))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> bookService.deactivateBook(999999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void requestRequiresTitleAuthorCategoryAndPrice() {
        Set<ConstraintViolation<BookRequestDto>> violations = validator.validate(new BookRequestDto());

        assertThat(violations)
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactlyInAnyOrder("title", "author", "category", "price");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "1.001", "100000000.00"})
    void requestRejectsInvalidPrices(String price) {
        BookRequestDto request = request("Book", "Author", "Fiction", price);

        assertThat(validator.validate(request))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("price");
    }

    @Test
    void validRequestIsAccepted() {
        assertThat(validator.validate(request("Book", "Author", "Fiction", "0.01"))).isEmpty();
    }

    @Test
    void adminCanCreateUpdateAndDeactivateBook() throws Exception {
        mockMvc.perform(post("/api/v1/admin/books")
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"New Book","author":"Author","category":"Fiction",
                                 "price":19.99,"totalQuantity":3}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.totalQuantity").value(3))
                .andExpect(jsonPath("$.availableQuantity").value(3));

        long id = jdbcTemplate.queryForObject("select id from books where title = ?", Long.class, "New Book");
        mockMvc.perform(put("/api/v1/admin/books/{id}", id)
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Updated Book","author":"Author","category":"Fiction","price":25.75}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated Book"));
        mockMvc.perform(delete("/api/v1/admin/books/{id}", id).with(user("admin").roles("ADMIN")))
                .andExpect(status().isNoContent());
        entityManager.flush();
        entityManager.clear();
        mockMvc.perform(get("/api/v1/books/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void adminCannotCreateBookWithoutValidQuantity() throws Exception {
        mockMvc.perform(post("/api/v1/admin/books")
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Book","author":"Author","category":"Fiction",
                                 "price":19.99,"totalQuantity":0}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.totalQuantity").exists());
        assertThat(jdbcTemplate.queryForObject("select count(*) from books", Integer.class)).isZero();
    }

    @Test
    void anonymousAndCustomerCannotModifyBooks() throws Exception {
        long id = insertBook("Book", "Author", "Fiction", true, "2024-01-01 10:00:00");
        String body = """
                {"title":"Changed","author":"Author","category":"Fiction","price":12.50,"totalQuantity":3}
                """;

        mockMvc.perform(post("/api/v1/admin/books").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/admin/books").with(user("customer").roles("CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/admin/books/{id}", id).with(user("customer").roles("CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/admin/books/{id}", id).with(user("customer").roles("CUSTOMER")))
                .andExpect(status().isForbidden());
        assertThat(jdbcTemplate.queryForObject("select title from books where id = ?", String.class, id))
                .isEqualTo("Book");
    }

    private long insertBook(String title, String author, String category, boolean active, String createdAt) {
        jdbcTemplate.update("""
                insert into books (title, author, category, price, active, created_at, total_quantity, available_quantity)
                values (?, ?, ?, ?, ?, ?, 3, 3)
                """, title, author, category, new BigDecimal("12.50"), active,
                java.sql.Timestamp.valueOf(createdAt));
        return jdbcTemplate.queryForObject("select id from books where title = ?", Long.class, title);
    }

    private BookRequestDto request(String title, String author, String category, String price) {
        BookRequestDto request = new BookRequestDto();
        request.setTitle(title);
        request.setAuthor(author);
        request.setCategory(category);
        request.setPrice(new BigDecimal(price));
        return request;
    }
}
