package com.ebookstore.payment.service;

import com.ebookstore.book.entity.Book;
import com.ebookstore.book.repository.BookRepository;
import com.ebookstore.exception.PaymentProcessException;
import com.ebookstore.order.entity.Order;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PaymentInventoryRelease {

    private final BookRepository bookRepository;

    public void releaseReservedQuantity(Order order) {
        order.getItems().forEach(item -> {
            Book book = bookRepository.findByIdForUpdate(item.getBookId())
                    .orElseThrow(() ->
                            new PaymentProcessException(
                                    "Book not found: " + item.getBookId()
                            )
                    );

            book.releaseQuantity(item.getQuantity());
        });
    }
}

