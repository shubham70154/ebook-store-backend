package com.ebookstore.payment.dto;

import com.ebookstore.payment.constant.PaymentMethod;
import com.ebookstore.payment.constant.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentResponseDto(
        Long id,
        Long orderId,
        BigDecimal amount,
        PaymentStatus status,
        PaymentMethod paymentMethod,
        String transactionReference,
        LocalDateTime createdAt
) {
}