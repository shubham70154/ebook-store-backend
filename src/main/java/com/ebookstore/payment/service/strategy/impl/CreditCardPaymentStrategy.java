package com.ebookstore.payment.service.strategy.impl;

import com.ebookstore.order.entity.Order;
import com.ebookstore.payment.constant.PaymentMethod;
import com.ebookstore.payment.service.strategy.PaymentProcessingResult;
import com.ebookstore.payment.service.strategy.PaymentStrategy;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class CreditCardPaymentStrategy implements PaymentStrategy {

    @Override
    public PaymentMethod getPaymentMethod() {
        return PaymentMethod.CREDIT_CARD;
    }

    @Override
    public PaymentProcessingResult process(Order order) {

        log.info(
                "Processing credit card payment for order {}. Amount: {}",
                order.getId(),
                order.getTotalAmount()
        );

        log.info("Credit card payment successful for order {}", order.getId());

        return PaymentProcessingResult.successful(
                PaymentMethod.CREDIT_CARD
        );
    }
}
