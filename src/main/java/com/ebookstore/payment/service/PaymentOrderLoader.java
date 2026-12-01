package com.ebookstore.payment.service;

import com.ebookstore.auth.entity.User;
import com.ebookstore.auth.repository.UserRepository;
import com.ebookstore.exception.PaymentProcessException;
import com.ebookstore.order.entity.Order;
import com.ebookstore.order.entity.OrderStatus;
import com.ebookstore.order.repository.OrderRepository;
import com.ebookstore.payment.entity.Payment;
import com.ebookstore.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class PaymentOrderLoader {

    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;

    public User loadUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() ->
                        new PaymentProcessException("User not found"));
    }

    public Order loadOrderForUpdate(String username, Long orderId) {
        User user = loadUser(username);

        return orderRepository.findByIdAndUser_IdForUpdate(orderId, user.getId())
                .orElseThrow(() ->
                        new PaymentProcessException(
                                String.format("Order not found: %d", orderId)
                        ));
    }

    public Optional<Payment> findExistingPayment(Long orderId) {
        return paymentRepository.findByOrder_Id(orderId);
    }

    public void validatePendingOrder(Order order) {
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new PaymentProcessException(
                    "Payment cannot be processed for order status: "
                            + order.getStatus()
            );
        }

        if (!LocalDateTime.now().isBefore(order.getReservationExpiresAt())) {
            throw new PaymentProcessException(
                    "Payment reservation has expired"
            );
        }
    }
}

