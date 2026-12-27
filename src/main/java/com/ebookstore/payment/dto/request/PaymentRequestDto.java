
package com.ebookstore.payment.dto.request;

import jakarta.validation.constraints.NotNull;

public record PaymentRequestDto(

        @NotNull(message = "simulateFailure is required")
        Boolean simulateFailure

) {
}
