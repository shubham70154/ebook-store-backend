package com.ebookstore.payment.service.impl;

import com.ebookstore.auth.entity.User;
import com.ebookstore.auth.repository.UserRepository;
import com.ebookstore.exception.PaymentProcessException;
import com.ebookstore.exception.UnsupportedPaymentException;
import com.ebookstore.order.constant.OrderStatus;
import com.ebookstore.order.entity.Order;
import com.ebookstore.order.repository.OrderRepository;
import com.ebookstore.order.service.StockReservationService;
import com.ebookstore.payment.constant.PaymentMethod;
import com.ebookstore.payment.constant.PaymentStatus;
import com.ebookstore.payment.dto.PaymentResponseDto;
import com.ebookstore.payment.entity.Payment;
import com.ebookstore.payment.repository.PaymentRepository;
import com.ebookstore.payment.service.PaymentService;
import com.ebookstore.payment.service.strategy.PaymentProcessingResult;
import com.ebookstore.payment.service.strategy.PaymentStrategy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentServiceImpl implements PaymentService {

    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final StockReservationService stockReservationService;
    private final List<PaymentStrategy> paymentStrategies;

    @Override
    @Transactional
    public PaymentResponseDto processPayment(
            String username,
            Long orderId,
            PaymentMethod paymentMethod) {

        Order order = findOrderForUpdate(username, orderId);

        // Already paid (or failed) before? Return that result, don't charge again.
        Optional<Payment> existingPayment = paymentRepository.findByOrder_Id(orderId);
        if (existingPayment.isPresent()) {
            log.info("Payment already processed for order {}", orderId);
            return toResponseDto(existingPayment.get());
        }

        validateOrderCanBePaid(order);

        PaymentStrategy strategy = findStrategy(paymentMethod);
        PaymentProcessingResult result = strategy.process(order);

        if (result.status() == PaymentStatus.SUCCESS) {
            return handleSuccess(order, result);
        }

        return handleFailure(order, result, paymentMethod);
    }

    // Lock the order so it can't be paid twice at the same time
    // or expired by the scheduler while we are paying it.
    private Order findOrderForUpdate(String username, Long orderId) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() ->
                        new PaymentProcessException("User not found"));

        return orderRepository
                .findByIdAndUser_IdForUpdate(orderId, user.getId())
                .orElseThrow(() ->
                        new PaymentProcessException(
                                String.format("Order not found: %d", orderId)
                        ));
    }

    private void validateOrderCanBePaid(Order order) {
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new PaymentProcessException(
                    "Payment cannot be processed for order status: "
                            + order.getStatus()
            );
        }

        // Scheduler may not have run yet, so check the expiry time here as well.
        if (!LocalDateTime.now().isBefore(order.getReservationExpiresAt())) {
            throw new PaymentProcessException("Payment reservation has expired");
        }
    }

    private PaymentStrategy findStrategy(PaymentMethod paymentMethod) {
        return paymentStrategies.stream()
                .filter(s -> s.getPaymentMethod() == paymentMethod)
                .findFirst()
                .orElseThrow(() ->
                        new UnsupportedPaymentException(
                                String.format("Unsupported payment method: %s", paymentMethod)
                        ));
    }

    private PaymentResponseDto handleSuccess(Order order, PaymentProcessingResult result) {
        order.markPaid();

        Payment payment = Payment.create(
                order,
                result.status(),
                result.paymentMethod(),
                result.transactionReference()
        );

        Payment savedPayment = paymentRepository.save(payment);
        log.info("Order {} paid successfully using {}", order.getId(), result.paymentMethod());
        return toResponseDto(savedPayment);
    }

    private PaymentResponseDto handleFailure(
            Order order,
            PaymentProcessingResult result,
            PaymentMethod paymentMethod) {

        order.markPaymentFailed();
        stockReservationService.release(order);

        PaymentProcessingResult failedResult = result.status() == null
                ? PaymentProcessingResult.failed(paymentMethod)
                : result;

        Payment failedPayment = Payment.create(
                order,
                PaymentStatus.FAILED,
                failedResult.paymentMethod(),
                failedResult.transactionReference()
        );

        Payment savedFailure = paymentRepository.saveAndFlush(failedPayment);
        log.info("Payment failed for order {}; inventory released", order.getId());
        return toResponseDto(savedFailure);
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