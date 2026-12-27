package com.ebookstore.payment.service.strategy;

import com.ebookstore.payment.constant.PaymentMethod;
import com.ebookstore.payment.constant.PaymentStatus;

import java.util.UUID;

public record PaymentProcessingResult(
        PaymentStatus status,
        PaymentMethod paymentMethod,
        String transactionReference
) {

    public static PaymentProcessingResult successful(
            PaymentMethod paymentMethod
    ) {
        return new PaymentProcessingResult(
                PaymentStatus.SUCCESS,
                paymentMethod,
                String.format("DEMO-%s", UUID.randomUUID())
        );
    }

    public static PaymentProcessingResult failed(
            PaymentMethod paymentMethod
    ) {
        return new PaymentProcessingResult(
                PaymentStatus.FAILED,
                paymentMethod,
                String.format("DEMO-FAILED-%s", UUID.randomUUID())
        );
    }
}