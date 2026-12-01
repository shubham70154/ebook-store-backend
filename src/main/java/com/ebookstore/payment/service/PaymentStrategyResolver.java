package com.ebookstore.payment.service;

import com.ebookstore.exception.UnsupportedPaymentException;
import com.ebookstore.payment.entity.PaymentMethod;
import com.ebookstore.payment.service.strategy.PaymentStrategy;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class PaymentStrategyResolver {

    private final List<PaymentStrategy> paymentStrategies;

    public PaymentStrategyResolver(List<PaymentStrategy> paymentStrategies) {
        this.paymentStrategies = paymentStrategies;
    }

    public PaymentStrategy resolve(PaymentMethod paymentMethod) {
        return paymentStrategies.stream()
                .filter(strategy -> strategy.getPaymentMethod() == paymentMethod)
                .findFirst()
                .orElseThrow(() ->
                        new UnsupportedPaymentException(
                                String.format("Unsupported payment method: %s", paymentMethod)
                        )
                );
    }
}

