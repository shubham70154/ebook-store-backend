package com.ebookstore.order.service.impl;

import com.ebookstore.auth.entity.User;
import com.ebookstore.auth.repository.UserRepository;
import com.ebookstore.cart.repository.CartRepository;
import com.ebookstore.order.dto.response.OrderResponseDto;
import com.ebookstore.order.entity.Order;
import com.ebookstore.order.mapper.OrderMapper;
import com.ebookstore.order.repository.OrderRepository;
import com.ebookstore.order.service.StockReservationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CartRepository cartRepository;
    @Mock
    private StockReservationService stockReservationService;
    @Mock
    private OrderMapper orderMapper;
    @Mock
    private User user;
    @Mock
    private Order order;

    @Test
    void repeatedCheckoutReturnsExistingOrder() {
        when(userRepository.findByUsernameForUpdate("customer")).thenReturn(Optional.of(user));
        when(user.getId()).thenReturn(1L);
        when(orderRepository.findByUser_IdAndIdempotencyKey(1L, "same-key"))
                .thenReturn(Optional.of(order));

        OrderResponseDto response = new OrderResponseDto(
                42L, null, null, java.util.List.of(), null, null);
        when(orderMapper.toResponseDto(order)).thenReturn(response);

        OrderServiceImpl service = new OrderServiceImpl(
                orderRepository,
                userRepository,
                cartRepository,
                stockReservationService,
                orderMapper
        );

        OrderResponseDto first = service.checkout("customer", "same-key");
        OrderResponseDto second = service.checkout("customer", "same-key");

        assertEquals(42L, first.id());
        assertEquals(42L, second.id());
    }
}