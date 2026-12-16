package com.ebookstore.order.service.impl;

import com.ebookstore.book.entity.Book;
import com.ebookstore.book.repository.BookRepository;
import com.ebookstore.exception.BookNotFoundException;
import com.ebookstore.exception.ConflictException;
import com.ebookstore.order.entity.Order;
import com.ebookstore.order.entity.OrderItem;
import com.ebookstore.order.service.StockReservationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StockReservationServiceImpl implements StockReservationService {

    private final BookRepository bookRepository;

    @Override
    public Book reserve(Long bookId, int quantity) {
        // Lock the book first, so two users can't buy the last copy at the same time.
        Book book = findBookForUpdate(bookId);

        if (!book.isActive()) {
            throw new ConflictException(
                    String.format("Book is no longer available: %s", book.getTitle())
            );
        }

        book.reserveQuantity(quantity);
        return book;
    }

    @Override
    public void release(Order order) {
        // Same lock order as checkout (by book id) to avoid deadlocks.
        List<OrderItem> items = order.getItems().stream()
                .sorted(Comparator.comparingLong(OrderItem::getBookId))
                .toList();

        for (OrderItem item : items) {
            Book book = findBookForUpdate(item.getBookId());
            book.releaseQuantity(item.getQuantity());
        }
    }

    private Book findBookForUpdate(Long bookId) {
        return bookRepository.findByIdForUpdate(bookId)
                .orElseThrow(() ->
                        new BookNotFoundException(
                                String.format("Book not found: %d", bookId)
                        ));
    }
}

