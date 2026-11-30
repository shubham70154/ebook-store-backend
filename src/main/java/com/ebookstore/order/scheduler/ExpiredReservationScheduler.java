package com.ebookstore.order.scheduler;

import com.ebookstore.book.entity.Book;
import com.ebookstore.book.repository.BookRepository;
import com.ebookstore.exception.BookNotFoundException;
import com.ebookstore.order.entity.Order;
import com.ebookstore.order.entity.OrderItem;
import com.ebookstore.order.entity.OrderStatus;
import com.ebookstore.order.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class ExpiredReservationScheduler {

    private final OrderRepository orderRepository;
    private final BookRepository bookRepository;

    @Scheduled(fixedDelayString = "${order.reservation-expiry.fixed-delay-ms:60000}")
    @Transactional
    public void expireReservations() {
        LocalDateTime now = LocalDateTime.now();

        List<Order> expiredOrders = orderRepository
                .findExpiredPendingOrdersForUpdate(
                        OrderStatus.PENDING_PAYMENT,
                        now
                );

        for (Order order : expiredOrders) {
            order.getItems().stream()
                    .sorted(Comparator.comparingLong(OrderItem::getBookId))
                    .forEach(item -> {
                        Book book = bookRepository.findByIdForUpdate(item.getBookId())
                                .orElseThrow(() ->
                                        new BookNotFoundException(
                                                String.format("Book not found: %d", item.getBookId())
                                        ));

                        book.releaseQuantity(item.getQuantity());
                    });

            order.markExpired();
        }

        if (!expiredOrders.isEmpty()) {
            log.info("Expired {} unpaid order reservations", expiredOrders.size());
        }
    }
}
