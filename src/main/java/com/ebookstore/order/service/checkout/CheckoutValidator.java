package com.ebookstore.order.service.checkout;

import org.springframework.stereotype.Component;

@Component
public class CheckoutValidator {

    public void validateIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null
                || idempotencyKey.isBlank()
                || idempotencyKey.length() > 100) {

            throw new IllegalArgumentException(
                    "A valid Idempotency-Key header is required"
            );
        }
    }
}

