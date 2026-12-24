package com.ebookstore.cart;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:cart_tests;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.admin.username="
})
@AutoConfigureMockMvc
class CartIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Long bookId;

    @BeforeEach
    void setUp() throws Exception {
        jdbcTemplate.update("delete from cart_items");
        jdbcTemplate.update("delete from carts");
        jdbcTemplate.update("delete from books");
        jdbcTemplate.update("delete from user_roles");
        jdbcTemplate.update("delete from users");

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"john","email":"john@example.com","password":"password123"}
                                """))
                .andExpect(status().isCreated());

        // a book priced 10.00 with 5 copies in stock
        jdbcTemplate.update("""
                insert into books (title, author, category, price, active, created_at, total_quantity, available_quantity)
                values ('Clean Code', 'Robert Martin', 'Programming', 10.00, true, current_timestamp, 5, 5)
                """);
        bookId = jdbcTemplate.queryForObject("select id from books", Long.class);
    }

    @Test
    void shouldNotAllowCartAccessWithoutLogin() throws Exception {
        mockMvc.perform(get("/api/v1/cart"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldShowEmptyCartForNewUser() throws Exception {
        mockMvc.perform(get("/api/v1/cart").with(httpBasic("john", "password123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.totalQuantity").value(0));
    }

    @Test
    void shouldAddBookToCart() throws Exception {
        addToCart(2);

        mockMvc.perform(get("/api/v1/cart").with(httpBasic("john", "password123")))
                .andExpect(jsonPath("$.items[0].title").value("Clean Code"))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.subtotal").value(20.0));
    }

    @Test
    void shouldNotAddMoreBooksThanAvailable() throws Exception {
        mockMvc.perform(post("/api/v1/cart/items")
                        .with(httpBasic("john", "password123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\":" + bookId + ",\"quantity\":6}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldUpdateItemQuantity() throws Exception {
        Integer itemId = addToCart(1);

        mockMvc.perform(put("/api/v1/cart/items/" + itemId)
                        .with(httpBasic("john", "password123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(3))
                .andExpect(jsonPath("$.subtotal").value(30.0));
    }

    @Test
    void shouldRemoveItemFromCart() throws Exception {
        Integer itemId = addToCart(1);

        mockMvc.perform(delete("/api/v1/cart/items/" + itemId).with(httpBasic("john", "password123")))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/cart").with(httpBasic("john", "password123")))
                .andExpect(jsonPath("$.items").isEmpty());
    }

    private Integer addToCart(int quantity) throws Exception {
        String response = mockMvc.perform(post("/api/v1/cart/items")
                        .with(httpBasic("john", "password123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\":" + bookId + ",\"quantity\":" + quantity + "}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        return JsonPath.read(response, "$.items[0].id");
    }
}
