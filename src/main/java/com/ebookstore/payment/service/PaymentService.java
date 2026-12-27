
package com.ebookstore.payment.service;

import com.ebookstore.payment.dto.response.PaymentResponseDto;

public interface PaymentService {

    PaymentResponseDto processPayment(
            String username,
            Long orderId,
            boolean simulateFailure
    );
}
