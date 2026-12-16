package com.ebookstore.order.service.impl;

import com.ebookstore.auth.entity.User;
import com.ebookstore.auth.repository.UserRepository;
import com.ebookstore.book.entity.Book;
import com.ebookstore.cart.entity.Cart;
import com.ebookstore.cart.entity.CartItem;
import com.ebookstore.cart.repository.CartRepository;
import com.ebookstore.exception.ConflictException;
import com.ebookstore.exception.OrderNotFoundException;
import com.ebookstore.exception.UserNotFoundException;
import com.ebookstore.order.dto.response.OrderResponseDto;
import com.ebookstore.order.entity.Order;
import com.ebookstore.order.mapper.OrderMapper;
import com.ebookstore.order.repository.OrderRepository;
import com.ebookstore.order.service.OrderService;
import com.ebookstore.order.service.StockReservationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderServiceImpl implements OrderService {

    @Value("${order.reservation-minutes}")
    private int reservationMinutes;

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final CartRepository cartRepository;
    private final StockReservationService stockReservationService;
    private final OrderMapper orderMapper;

    /**
     * Creates an order from the user's cart.
     * If the same Idempotency-Key is sent again, the old order is returned.
     */
    @Override
    @Transactional
    public OrderResponseDto checkout(
            String username,
            String idempotencyKey) {

        validateIdempotencyKey(idempotencyKey);

        // Lock the user so two checkouts of the same user don't run at the same time.
        User user = userRepository.findByUsernameForUpdate(username)
                .orElseThrow(() ->
                        new UserNotFoundException("User not found"));

        // Same key used before? Return that order instead of creating a new one.
        Optional<Order> existingOrder = orderRepository
                .findByUser_IdAndIdempotencyKey(
                        user.getId(),
                        idempotencyKey
                );

        if (existingOrder.isPresent()) {
            log.info("Returning existing order for idempotency request, orderId={}", existingOrder.get().getId());
            return orderMapper.toResponseDto(existingOrder.get());
        }

        Order savedOrder = placeOrder(user, idempotencyKey);

        log.info("Checkout completed for user={}, orderId={}", username, savedOrder.getId());

        return orderMapper.toResponseDto(savedOrder);
    }

    private Order placeOrder(User user, String idempotencyKey) {

        // No cart lock needed here, the user is already locked above.
        Cart cart = cartRepository.findByUser_Id(user.getId())
                .orElseThrow(() ->
                        new ConflictException("Your cart is empty"));

        if (cart.getItems().isEmpty()) {
            throw new ConflictException("Your cart is empty");
        }

        // Stock is kept only for a few minutes. If not paid in time, the scheduler releases it.
        Order order = Order.create(
                user,
                idempotencyKey,
                LocalDateTime.now().plusMinutes(reservationMinutes)
        );

        // Always lock books in the same order (by id) to avoid deadlocks.
        List<CartItem> cartItems = cart.getItems().stream()
                .sorted(Comparator.comparing(item -> item.getBook().getId()))
                .toList();

        for (CartItem cartItem : cartItems) {
            int quantity = cartItem.getQuantity();
            Book book = stockReservationService.reserve(cartItem.getBook().getId(), quantity);

            order.addItem(
                    book,
                    book.getTitle(),
                    book.getAuthor(),
                    book.getPrice(),
                    quantity
            );
        }

        Order savedOrder = orderRepository.saveAndFlush(order);
        cart.clearItems();

        return savedOrder;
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

    // Key is required for safe retry. Max 100 chars, same as the DB column.
    private void validateIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null
                || idempotencyKey.isBlank()
                || idempotencyKey.length() > 100) {

            throw new IllegalArgumentException(
                    "A valid Idempotency-Key header is required"
            );
        }
    }
}