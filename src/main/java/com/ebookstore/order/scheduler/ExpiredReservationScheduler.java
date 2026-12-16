package com.ebookstore.order.scheduler;

import com.ebookstore.order.entity.Order;
import com.ebookstore.order.entity.OrderStatus;
import com.ebookstore.order.repository.OrderRepository;
import com.ebookstore.order.service.StockReservationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class ExpiredReservationScheduler {

    private final OrderRepository orderRepository;
    private final StockReservationService stockReservationService;

    @Scheduled(fixedDelayString = "${order.reservation-expiry.fixed-delay-ms}")
    @Transactional
    public void expireReservations() {
        List<Order> expiredOrders = orderRepository
                .findExpiredPendingOrdersForUpdate(
                        OrderStatus.PENDING_PAYMENT,
                        LocalDateTime.now()
                );

        for (Order order : expiredOrders) {
            stockReservationService.release(order);
            order.markExpired();
        }

        if (!expiredOrders.isEmpty()) {
            log.info("Expired {} unpaid order reservations", expiredOrders.size());
        }
    }
}