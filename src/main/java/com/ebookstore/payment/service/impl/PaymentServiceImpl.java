package com.ebookstore.payment.service.impl;

import com.ebookstore.order.entity.Order;
import com.ebookstore.payment.dto.PaymentResponseDto;
import com.ebookstore.payment.entity.Payment;
import com.ebookstore.payment.entity.PaymentMethod;
import com.ebookstore.payment.service.PaymentOrderLoader;
import com.ebookstore.payment.service.PaymentOutcomeHandler;
import com.ebookstore.payment.service.PaymentService;
import com.ebookstore.payment.service.PaymentStrategyResolver;
import com.ebookstore.payment.service.strategy.PaymentProcessingResult;
import com.ebookstore.payment.service.strategy.PaymentStrategy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentServiceImpl implements PaymentService {

    private final PaymentOrderLoader orderLoader;
    private final PaymentStrategyResolver strategyResolver;
    private final PaymentOutcomeHandler outcomeHandler;

    @Override
    @Transactional
    public PaymentResponseDto processPayment(
            String username,
            Long orderId,
            PaymentMethod paymentMethod) {

        Order order = orderLoader.loadOrderForUpdate(username, orderId);

        var existingPayment = orderLoader.findExistingPayment(orderId);
        if (existingPayment.isPresent()) {
            log.info("Payment already processed for order {}", orderId);
            return toResponseDto(existingPayment.get());
        }

        orderLoader.validatePendingOrder(order);

        PaymentStrategy strategy = strategyResolver.resolve(paymentMethod);
        PaymentProcessingResult result = strategy.process(order);

        Payment payment = outcomeHandler.handle(order, orderId, result);
        return toResponseDto(payment);
    }

    private PaymentResponseDto toResponseDto(Payment payment) {
        return new PaymentResponseDto(
                payment.getId(),
                payment.getOrder().getId(),
                payment.getAmount(),
                payment.getStatus(),
                payment.getPaymentMethod(),
                payment.getTransactionReference(),
                payment.getCreatedAt()
        );
    }
}