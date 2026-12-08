package com.ebookstore.order.scheduler;

import com.ebookstore.book.entity.Book;
import com.ebookstore.book.repository.BookRepository;
import com.ebookstore.order.entity.Order;
import com.ebookstore.order.entity.OrderItem;
import com.ebookstore.order.entity.OrderStatus;
import com.ebookstore.order.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExpiredReservationSchedulerTest {

    @Mock private OrderRepository orderRepository;
    @Mock private BookRepository bookRepository;
    @Mock private Order order;
    @Mock private OrderItem orderItem;
    @Mock private Book book;

    @Test
    void expiredReservationReleasesStockAndMarksOrderExpired() {
        when(orderRepository.findExpiredPendingOrdersForUpdate(
                eq(OrderStatus.PENDING_PAYMENT),
                any()
        )).thenReturn(List.of(order));
        when(order.getItems()).thenReturn(List.of(orderItem));
        when(orderItem.getBookId()).thenReturn(20L);
        when(orderItem.getQuantity()).thenReturn(3);
        when(bookRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(book));

        ExpiredReservationScheduler scheduler =
                new ExpiredReservationScheduler(orderRepository, bookRepository);

        scheduler.expireReservations();

        verify(book).releaseQuantity(3);
        verify(order).markExpired();
    }

    @Test
    void shouldDoNothingWhenThereAreNoExpiredOrders() {
        when(orderRepository.findExpiredPendingOrdersForUpdate(
                eq(OrderStatus.PENDING_PAYMENT),
                any()
        )).thenReturn(List.of());

        ExpiredReservationScheduler scheduler =
                new ExpiredReservationScheduler(orderRepository, bookRepository);

        scheduler.expireReservations();
    }
}