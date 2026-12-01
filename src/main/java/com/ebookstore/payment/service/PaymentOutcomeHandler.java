package com.ebookstore.payment.service;

import com.ebookstore.order.entity.Order;
import com.ebookstore.payment.entity.Payment;
import com.ebookstore.payment.entity.PaymentStatus;
import com.ebookstore.payment.repository.PaymentRepository;
import com.ebookstore.payment.service.strategy.PaymentProcessingResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentOutcomeHandler {

    private final PaymentRepository paymentRepository;
    private final PaymentInventoryRelease inventoryRelease;

    public Payment handle(
            Order order,
            Long orderId,
            PaymentProcessingResult result) {

        if (result.status() == null
                || result.status() != PaymentStatus.SUCCESS) {

            order.markPaymentFailed();
            inventoryRelease.releaseReservedQuantity(order);

            PaymentProcessingResult failedResult = result.status() == null
                    ? PaymentProcessingResult.failed(result.paymentMethod())
                    : result;

            Payment failedPayment = Payment.create(
                    order,
                    PaymentStatus.FAILED,
                    failedResult.paymentMethod(),
                    failedResult.transactionReference()
            );

            Payment savedFailure = paymentRepository.saveAndFlush(failedPayment);
            log.info("Payment failed for order {}; inventory released", orderId);
            return savedFailure;
        }

        order.markPaid();

        Payment payment = Payment.create(
                order,
                result.status(),
                result.paymentMethod(),
                result.transactionReference()
        );

        Payment savedPayment = paymentRepository.save(payment);
        log.info("Order {} paid successfully", orderId);
        return savedPayment;
    }
}

