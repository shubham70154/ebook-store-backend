package com.ebookstore.book;

import com.ebookstore.book.entity.Book;
import com.ebookstore.exception.ConflictException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BookInventoryTests {

    @Test
    void reservingAndReleasingCopiesUpdatesAvailability() {
        Book book = bookWithQuantity(3);

        book.reserveQuantity(2);
        assertThat(book.getTotalQuantity()).isEqualTo(3);
        assertThat(book.getAvailableQuantity()).isEqualTo(1);

        book.releaseQuantity(2);
        assertThat(book.getAvailableQuantity()).isEqualTo(3);
    }

    @Test
    void reservationRejectsUnavailableOrInvalidQuantities() {
        Book book = bookWithQuantity(3);

        assertThatThrownBy(() -> book.reserveQuantity(4)).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> book.reserveQuantity(0)).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> book.reserveQuantity(-1)).isInstanceOf(ConflictException.class);
        assertThat(book.getAvailableQuantity()).isEqualTo(3);

        book.deactivate();
        assertThatThrownBy(() -> book.reserveQuantity(1)).isInstanceOf(ConflictException.class);
        assertThat(book.getAvailableQuantity()).isEqualTo(3);
    }

    @Test
    void releaseCannotExceedReservedQuantityOrBeNonPositive() {
        Book book = bookWithQuantity(3);
        book.reserveQuantity(1);

        assertThatThrownBy(() -> book.releaseQuantity(2)).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> book.releaseQuantity(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> book.releaseQuantity(-1)).isInstanceOf(IllegalArgumentException.class);
        assertThat(book.getAvailableQuantity()).isEqualTo(2);
    }

    @Test
    void changingTotalPreservesReservedCopies() {
        Book book = bookWithQuantity(5);
        book.reserveQuantity(2);

        book.updateTotalQuantity(7);
        assertThat(book.getTotalQuantity()).isEqualTo(7);
        assertThat(book.getAvailableQuantity()).isEqualTo(5);

        book.updateTotalQuantity(2);
        assertThat(book.getTotalQuantity()).isEqualTo(2);
        assertThat(book.getAvailableQuantity()).isZero();
    }

    @Test
    void totalCannotBeNegativeOrLessThanReservedCopies() {
        Book book = bookWithQuantity(5);
        book.reserveQuantity(2);

        assertThatThrownBy(() -> book.updateTotalQuantity(-1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> book.updateTotalQuantity(1)).isInstanceOf(ConflictException.class);
        assertThat(book.getTotalQuantity()).isEqualTo(5);
        assertThat(book.getAvailableQuantity()).isEqualTo(3);
    }

    private Book bookWithQuantity(int quantity) {
        return Book.create("Book", "Author", null, new BigDecimal("12.50"), quantity, "Fiction", null);
    }
}
