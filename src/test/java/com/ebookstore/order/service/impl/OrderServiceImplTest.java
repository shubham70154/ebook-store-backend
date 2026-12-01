package com.ebookstore.order.service.impl;

import com.ebookstore.auth.entity.User;
import com.ebookstore.auth.repository.UserRepository;
import com.ebookstore.order.dto.response.OrderResponseDto;
import com.ebookstore.order.entity.Order;
import com.ebookstore.order.mapper.OrderMapper;
import com.ebookstore.order.repository.OrderRepository;
import com.ebookstore.order.service.checkout.CheckoutCartLoader;
import com.ebookstore.order.service.checkout.CheckoutIdempotencyService;
import com.ebookstore.order.service.checkout.CheckoutInventoryService;
import com.ebookstore.order.service.checkout.CheckoutOrderService;
import com.ebookstore.order.service.checkout.CheckoutUserLoader;
import com.ebookstore.order.service.checkout.CheckoutValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock private OrderRepository orderRepository;
    @Mock private UserRepository userRepository;
    @Mock private OrderMapper orderMapper;
    @Mock private CheckoutValidator checkoutValidator;
    @Mock private CheckoutUserLoader checkoutUserLoader;
    @Mock private CheckoutIdempotencyService checkoutIdempotencyService;
    @Mock private CheckoutCartLoader checkoutCartLoader;
    @Mock private CheckoutInventoryService checkoutInventoryService;
    @Mock private CheckoutOrderService checkoutOrderService;
    @Mock private User user;
    @Mock private Order order;

    @Test
    void concurrentSameKeyRequestsReturnExistingOrder() throws Exception {
        when(checkoutUserLoader.loadUserForCheckout("customer")).thenReturn(user);
        when(checkoutIdempotencyService.findExistingOrder(user, "same-key"))
                .thenReturn(Optional.of(order));
        when(order.getId()).thenReturn(42L);

        OrderResponseDto response = new OrderResponseDto(
                42L,
                null,
                null,
                java.util.List.of(),
                null,
                null
        );
        when(orderMapper.toResponseDto(order)).thenReturn(response);

        OrderServiceImpl service = new OrderServiceImpl(
                orderRepository,
                userRepository,
                orderMapper,
                checkoutValidator,
                checkoutUserLoader,
                checkoutIdempotencyService,
                checkoutCartLoader,
                checkoutInventoryService,
                checkoutOrderService
        );

        ExecutorService executor = Executors.newFixedThreadPool(2);
        Future<OrderResponseDto> first = executor.submit(() ->
                service.checkout("customer", "same-key"));
        Future<OrderResponseDto> second = executor.submit(() ->
                service.checkout("customer", "same-key"));

        assertEquals(42L, first.get().id());
        assertEquals(42L, second.get().id());
        executor.shutdown();
    }
}

