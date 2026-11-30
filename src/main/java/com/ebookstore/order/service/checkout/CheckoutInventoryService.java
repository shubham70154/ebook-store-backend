package com.ebookstore.order.service.checkout;

import com.ebookstore.book.entity.Book;
import com.ebookstore.book.repository.BookRepository;
import com.ebookstore.cart.entity.Cart;
import com.ebookstore.cart.entity.CartItem;
import com.ebookstore.exception.BookNotFoundException;
import com.ebookstore.exception.ConflictException;
import com.ebookstore.order.entity.Order;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Comparator;

@Component
@RequiredArgsConstructor
public class CheckoutInventoryService {

    private final BookRepository bookRepository;

    public void reserveItems(Order order, Cart cart) {
        cart.getItems().stream()
                .sorted(Comparator.comparingLong(item ->
                        item.getBook().getId()))
                .forEach(cartItem -> reserveItem(order, cartItem));
    }

    private void reserveItem(Order order, CartItem cartItem) {
        Long bookId = cartItem.getBook().getId();
        int quantity = cartItem.getQuantity();

        Book book = bookRepository.findByIdForUpdate(bookId)
                .orElseThrow(() ->
                        new BookNotFoundException(
                                String.format("Book not found: %d", bookId)
                        ));

        if (!book.isActive()) {
            throw new ConflictException(
                    String.format("Book is no longer available: %s", book.getTitle())
            );
        }

        book.reserveQuantity(quantity);

        order.addItem(
                book.getId(),
                book.getTitle(),
                book.getAuthor(),
                book.getPrice(),
                quantity
        );
    }
}

