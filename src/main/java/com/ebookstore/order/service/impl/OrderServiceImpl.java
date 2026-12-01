package com.ebookstore.order.service.impl;

import com.ebookstore.auth.entity.User;
import com.ebookstore.auth.repository.UserRepository;
import com.ebookstore.cart.entity.Cart;
import com.ebookstore.order.dto.response.OrderResponseDto;
import com.ebookstore.order.entity.Order;
import com.ebookstore.order.mapper.OrderMapper;
import com.ebookstore.order.repository.OrderRepository;
import com.ebookstore.order.service.OrderService;
import com.ebookstore.order.service.checkout.CheckoutCartLoader;
import com.ebookstore.order.service.checkout.CheckoutIdempotencyService;
import com.ebookstore.order.service.checkout.CheckoutInventoryService;
import com.ebookstore.order.service.checkout.CheckoutOrderService;
import com.ebookstore.order.service.checkout.CheckoutUserLoader;
import com.ebookstore.order.service.checkout.CheckoutValidator;
import com.ebookstore.exception.UserNotFoundException;
import com.ebookstore.exception.OrderNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final OrderMapper orderMapper;
    private final CheckoutValidator checkoutValidator;
    private final CheckoutUserLoader checkoutUserLoader;
    private final CheckoutIdempotencyService checkoutIdempotencyService;
    private final CheckoutCartLoader checkoutCartLoader;
    private final CheckoutInventoryService checkoutInventoryService;
    private final CheckoutOrderService checkoutOrderService;

    @Override
    @Transactional
    public OrderResponseDto checkout(
            String username,
            String idempotencyKey) {

        checkoutValidator.validateIdempotencyKey(idempotencyKey);

        User user = checkoutUserLoader.loadUserForCheckout(username);

        var existingOrder = checkoutIdempotencyService
                .findExistingOrder(user, idempotencyKey);

        if (existingOrder.isPresent()) {
            log.info("Returning existing order for idempotency request, orderId={}", existingOrder.get().getId());
            return orderMapper.toResponseDto(existingOrder.get());
        }

        Cart cart = checkoutCartLoader.loadCart(user);

        Order order = checkoutOrderService.createPendingOrder(
                user,
                idempotencyKey
        );

        checkoutInventoryService.reserveItems(order, cart);

        Order savedOrder = checkoutOrderService.save(order);

        cart.clearItems();
        log.info("Checkout completed for user={}, orderId={}", username, savedOrder.getId());

        return orderMapper.toResponseDto(savedOrder);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OrderResponseDto> getMyOrders(String username, Pageable pageable) {

        User user = userRepository.findByUsername(username)
                .orElseThrow(() ->
                        new UserNotFoundException("User not found"));

        return orderRepository
                .findByUser_IdOrderByCreatedAtDesc(user.getId(), pageable)
                .map(orderMapper::toResponseDto);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponseDto getMyOrderById(
            String username,
            Long orderId) {

        User user = userRepository.findByUsername(username)
                .orElseThrow(() ->
                        new UserNotFoundException("User not found"));

        Order order = orderRepository.findByIdAndUser_Id(
                        orderId,
                        user.getId()
                )
                .orElseThrow(() ->
                        new OrderNotFoundException(
                                String.format("Order not found: %d", orderId)
                        ));

        return orderMapper.toResponseDto(order);
    }
}