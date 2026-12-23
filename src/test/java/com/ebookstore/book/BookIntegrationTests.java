package com.ebookstore.book;

import com.ebookstore.book.dto.request.BookRequestDto;
import com.ebookstore.book.dto.response.BookResponseDto;
import com.ebookstore.book.service.BookService;
import com.ebookstore.exception.ResourceNotFoundException;
import jakarta.persistence.EntityManager;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

    @Test
    void listingBooksReturnsOnlyActiveBooksNewestFirst() throws Exception {
        insertBook("Older Book", "First Author", "History", true, "2024-01-01 10:00:00");
        insertBook("Hidden Book", "Hidden Author", "History", false, "2024-01-03 10:00:00");
        insertBook("Newer Book", "Second Author", "Fiction", true, "2024-01-02 10:00:00");

        mockMvc.perform(get("/api/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Newer Book"))
                .andExpect(jsonPath("$[1].title").value("Older Book"));
    }

    @Test
    void listingBooksReturnsAnEmptyArrayWhenNoneAreActive() throws Exception {
        insertBook("Hidden Book", "Author", "Fiction", false, "2024-01-01 10:00:00");

        mockMvc.perform(get("/api/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void gettingAnActiveBookReturnsItsDetails() throws Exception {
        long id = insertBook("Book Title", "Book Author", "Fiction", true, "2024-01-01 10:00:00");

        mockMvc.perform(get("/api/books/{id}", id))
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

        mockMvc.perform(get("/api/books/{id}", inactiveId))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/books/{id}", inactiveId + 1000))
                .andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"voyage", "aDA", "scIenCe"})
    void searchMatchesTitleAuthorAndCategoryIgnoringCase(String keyword) throws Exception {
        insertBook("Voyage Home", "Ada Writer", "Science", true, "2024-01-01 10:00:00");
        insertBook("Other Book", "Other Author", "Fiction", true, "2024-01-02 10:00:00");
        insertBook("Voyage Hidden", "Ada Writer", "Science", false, "2024-01-03 10:00:00");

        mockMvc.perform(get("/api/books/search").param("keyword", "  " + keyword + "  "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Voyage Home"));
    }

    @Test
    void blankSearchReturnsAllActiveBooks() throws Exception {
        insertBook("First", "Author", "Fiction", true, "2024-01-01 10:00:00");
        insertBook("Second", "Author", "Fiction", true, "2024-01-02 10:00:00");
        insertBook("Hidden", "Author", "Fiction", false, "2024-01-03 10:00:00");

        mockMvc.perform(get("/api/books/search").param("keyword", "   "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].title", containsInAnyOrder("First", "Second")));
    }

    @Test
    void searchWithNoMatchesReturnsAnEmptyArray() throws Exception {
        insertBook("Book", "Author", "Fiction", true, "2024-01-01 10:00:00");

        mockMvc.perform(get("/api/books/search").param("keyword", "unmatched"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void createBookPersistsAnActiveBook() {
        BookRequestDto request = request("  New Book  ", "  An Author  ", "  Fiction  ", "19.99");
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
        mockMvc.perform(get("/api/books/{id}", id)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/books")).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/books/search").param("keyword", "Book"))
                .andExpect(jsonPath("$.length()").value(0));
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

    private long insertBook(String title, String author, String category, boolean active, String createdAt) {
        jdbcTemplate.update("""
                insert into books (title, author, category, price, active, created_at)
                values (?, ?, ?, ?, ?, ?)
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
