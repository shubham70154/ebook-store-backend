package com.ebookstore.order.scheduler;

import com.ebookstore.order.constant.OrderStatus;
import com.ebookstore.order.entity.Order;
import com.ebookstore.order.repository.OrderRepository;
import com.ebookstore.order.service.StockReservationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExpiredReservationSchedulerTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private StockReservationService stockReservationService;
    @Mock
    private Order order;

    @Test
    void expiredReservationReleasesStockAndMarksOrderExpired() {
        when(orderRepository.findExpiredPendingOrdersForUpdate(
                eq(OrderStatus.PENDING_PAYMENT),
                any()
        )).thenReturn(List.of(order));

        ExpiredReservationScheduler scheduler =
                new ExpiredReservationScheduler(orderRepository, stockReservationService);

        scheduler.expireReservations();

        verify(stockReservationService).release(order);
        verify(order).markExpired();
    }

    @Test
    void shouldDoNothingWhenThereAreNoExpiredOrders() {
        when(orderRepository.findExpiredPendingOrdersForUpdate(
                eq(OrderStatus.PENDING_PAYMENT),
                any()
        )).thenReturn(List.of());

        ExpiredReservationScheduler scheduler =
                new ExpiredReservationScheduler(orderRepository, stockReservationService);

        scheduler.expireReservations();
    }
}