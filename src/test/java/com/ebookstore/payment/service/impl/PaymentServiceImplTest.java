package com.ebookstore.payment.service.impl;

import com.ebookstore.order.entity.Order;
import com.ebookstore.payment.entity.Payment;
import com.ebookstore.payment.entity.PaymentMethod;
import com.ebookstore.payment.service.PaymentOrderLoader;
import com.ebookstore.payment.service.PaymentOutcomeHandler;
import com.ebookstore.payment.service.PaymentStrategyResolver;
import com.ebookstore.payment.service.strategy.PaymentProcessingResult;
import com.ebookstore.payment.service.strategy.PaymentStrategy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTest {

    @Mock private PaymentOrderLoader orderLoader;
    @Mock private PaymentStrategyResolver strategyResolver;
    @Mock private PaymentOutcomeHandler outcomeHandler;
    @Mock private Order order;
    @Mock private PaymentStrategy strategy;
    @Mock private Payment payment;

    @Test
    void processPaymentOrchestratesOrderStrategyAndOutcome() {
        when(orderLoader.loadOrderForUpdate("customer", 10L)).thenReturn(order);
        when(orderLoader.findExistingPayment(10L)).thenReturn(Optional.empty());
        when(strategyResolver.resolve(PaymentMethod.CREDIT_CARD)).thenReturn(strategy);
        PaymentProcessingResult result =
                PaymentProcessingResult.successful(PaymentMethod.CREDIT_CARD);
        when(strategy.process(order)).thenReturn(result);
        when(outcomeHandler.handle(order, 10L, result))
                .thenReturn(payment);
        when(payment.getOrder()).thenReturn(order);
        when(order.getId()).thenReturn(10L);

        PaymentServiceImpl service = new PaymentServiceImpl(
                orderLoader,
                strategyResolver,
                outcomeHandler
        );

        service.processPayment("customer", 10L, PaymentMethod.CREDIT_CARD);

        verify(orderLoader).validatePendingOrder(order);
        verify(strategy).process(order);
        verify(outcomeHandler).handle(order, 10L, result);
    }
}
