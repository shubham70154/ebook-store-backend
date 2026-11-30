package com.ebookstore.order.service.checkout;

import com.ebookstore.auth.entity.User;
import com.ebookstore.order.entity.Order;
import com.ebookstore.order.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class CheckoutIdempotencyService {

    private final OrderRepository orderRepository;

    public Optional<Order> findExistingOrder(User user, String idempotencyKey) {
        return orderRepository.findByUser_IdAndIdempotencyKey(
                user.getId(),
                idempotencyKey
        );
    }
}

