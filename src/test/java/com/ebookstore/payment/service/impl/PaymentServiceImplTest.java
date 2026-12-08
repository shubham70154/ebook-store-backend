package com.ebookstore.payment.service.impl;

import com.ebookstore.auth.entity.User;
import com.ebookstore.auth.repository.UserRepository;
import com.ebookstore.book.entity.Book;
import com.ebookstore.book.repository.BookRepository;
import com.ebookstore.order.entity.Order;
import com.ebookstore.order.entity.OrderItem;
import com.ebookstore.order.entity.OrderStatus;
import com.ebookstore.order.repository.OrderRepository;
import com.ebookstore.payment.entity.Payment;
import com.ebookstore.payment.entity.PaymentMethod;
import com.ebookstore.payment.repository.PaymentRepository;
import com.ebookstore.payment.service.strategy.PaymentProcessingResult;
import com.ebookstore.payment.service.strategy.PaymentStrategy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTest {

    @Mock private PaymentRepository paymentRepository;
    @Mock private OrderRepository orderRepository;
    @Mock private UserRepository userRepository;
    @Mock private BookRepository bookRepository;
    @Mock private PaymentStrategy strategy;
    @Mock private User user;
    @Mock private Order order;
    @Mock private Payment payment;
    @Mock private OrderItem orderItem;
    @Mock private Book book;

    @Test
    void shouldReturnExistingPaymentWithoutProcessingAgain() {
        when(userRepository.findByUsername("customer")).thenReturn(Optional.of(user));
        when(user.getId()).thenReturn(1L);
        when(orderRepository.findByIdAndUser_IdForUpdate(10L, 1L)).thenReturn(Optional.of(order));
        when(paymentRepository.findByOrder_Id(10L)).thenReturn(Optional.of(payment));
        when(payment.getOrder()).thenReturn(order);
        when(order.getId()).thenReturn(10L);

        PaymentServiceImpl service = buildService();

        service.processPayment("customer", 10L, PaymentMethod.CREDIT_CARD);

        verify(paymentRepository).findByOrder_Id(10L);
    }

    @Test
    void shouldReleaseInventoryAndMarkOrderFailedWhenPaymentFails() {
        when(userRepository.findByUsername("customer")).thenReturn(Optional.of(user));
        when(user.getId()).thenReturn(1L);
        when(orderRepository.findByIdAndUser_IdForUpdate(10L, 1L)).thenReturn(Optional.of(order));
        when(paymentRepository.findByOrder_Id(10L)).thenReturn(Optional.empty());
        when(order.getStatus()).thenReturn(OrderStatus.PENDING_PAYMENT);
        when(order.getReservationExpiresAt()).thenReturn(LocalDateTime.now().plusMinutes(10));
        when(strategy.getPaymentMethod()).thenReturn(PaymentMethod.CREDIT_CARD);
        when(strategy.process(order)).thenReturn(
                PaymentProcessingResult.failed(PaymentMethod.CREDIT_CARD));
        when(order.getItems()).thenReturn(List.of(orderItem));
        when(orderItem.getBookId()).thenReturn(20L);
        when(orderItem.getQuantity()).thenReturn(2);
        when(bookRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(book));
        when(order.getTotalAmount()).thenReturn(BigDecimal.valueOf(100));

        Payment savedPayment = org.mockito.Mockito.mock(Payment.class);
        when(paymentRepository.saveAndFlush(any(Payment.class))).thenReturn(savedPayment);
        when(savedPayment.getOrder()).thenReturn(order);
        when(order.getId()).thenReturn(10L);

        PaymentServiceImpl service = buildService();

        service.processPayment("customer", 10L, PaymentMethod.CREDIT_CARD);

        verify(order).markPaymentFailed();
        verify(book).releaseQuantity(2);
        verify(paymentRepository).saveAndFlush(any(Payment.class));
    }

    @Test
    void shouldMarkOrderPaidWhenPaymentSucceeds() {
        when(userRepository.findByUsername("customer")).thenReturn(Optional.of(user));
        when(user.getId()).thenReturn(1L);
        when(orderRepository.findByIdAndUser_IdForUpdate(10L, 1L)).thenReturn(Optional.of(order));
        when(paymentRepository.findByOrder_Id(10L)).thenReturn(Optional.empty());
        when(order.getStatus()).thenReturn(OrderStatus.PENDING_PAYMENT);
        when(order.getReservationExpiresAt()).thenReturn(LocalDateTime.now().plusMinutes(10));
        when(strategy.getPaymentMethod()).thenReturn(PaymentMethod.CREDIT_CARD);
        when(strategy.process(order)).thenReturn(
                PaymentProcessingResult.successful(PaymentMethod.CREDIT_CARD));
        when(order.getTotalAmount()).thenReturn(BigDecimal.valueOf(100));
        when(paymentRepository.save(any(Payment.class))).thenReturn(payment);
        when(payment.getOrder()).thenReturn(order);
        when(order.getId()).thenReturn(10L);

        PaymentServiceImpl service = buildService();

        service.processPayment("customer", 10L, PaymentMethod.CREDIT_CARD);

        verify(order).markPaid();
        verify(paymentRepository).save(any(Payment.class));
    }

    private PaymentServiceImpl buildService() {
        return new PaymentServiceImpl(
                paymentRepository,
                orderRepository,
                userRepository,
                bookRepository,
                List.of(strategy)
        );
    }
}