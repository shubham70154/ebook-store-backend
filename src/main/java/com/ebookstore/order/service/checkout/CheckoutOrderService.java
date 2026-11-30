package com.ebookstore.order.service.checkout;

import com.ebookstore.auth.entity.User;
import com.ebookstore.order.entity.Order;
import com.ebookstore.order.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class CheckoutOrderService {

    private static final int RESERVATION_MINUTES = 15;

    private final OrderRepository orderRepository;

    public Order createPendingOrder(User user, String idempotencyKey) {
        return Order.create(
                user,
                idempotencyKey,
                LocalDateTime.now().plusMinutes(RESERVATION_MINUTES)
        );
    }

    public Order save(Order order) {
        return orderRepository.saveAndFlush(order);
    }
}

