package com.ebookstore.book;

import com.ebookstore.book.entity.Book;
import com.ebookstore.exception.ConflictException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BookInventoryTests {

    private final Book book = Book.create("Clean Code", "Robert Martin", null,
            new BigDecimal("10.00"), 5, "Programming", null);

    @Test
    void shouldReduceStockWhenReserved() {
        book.reserveQuantity(2);

        assertEquals(3, book.getAvailableQuantity());
    }

    @Test
    void shouldNotReserveMoreThanAvailable() {
        assertThrows(ConflictException.class, () -> book.reserveQuantity(6));
    }

    @Test
    void shouldAddStockBackWhenReleased() {
        book.reserveQuantity(2);
        book.releaseQuantity(2);

        assertEquals(5, book.getAvailableQuantity());
    }
}
