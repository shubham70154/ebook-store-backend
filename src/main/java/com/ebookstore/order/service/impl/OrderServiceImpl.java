package com.ebookstore.order.service.impl;

import com.ebookstore.auth.entity.User;
import com.ebookstore.auth.repository.UserRepository;
import com.ebookstore.book.entity.Book;
import com.ebookstore.book.repository.BookRepository;
import com.ebookstore.cart.entity.Cart;
import com.ebookstore.cart.entity.CartItem;
import com.ebookstore.cart.repository.CartRepository;
import com.ebookstore.exception.BookNotFoundException;
import com.ebookstore.exception.ConflictException;
import com.ebookstore.exception.OrderNotFoundException;
import com.ebookstore.exception.UserNotFoundException;
import com.ebookstore.order.dto.response.OrderResponseDto;
import com.ebookstore.order.entity.Order;
import com.ebookstore.order.mapper.OrderMapper;
import com.ebookstore.order.repository.OrderRepository;
import com.ebookstore.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderServiceImpl implements OrderService {

    @Value("${order.reservation-minutes}")
    private int reservationMinutes;

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final CartRepository cartRepository;
    private final BookRepository bookRepository;
    private final OrderMapper orderMapper;

    @Override
    @Transactional
    public OrderResponseDto checkout(
            String username,
            String idempotencyKey) {

        validateIdempotencyKey(idempotencyKey);

        User user = userRepository.findByUsernameForUpdate(username)
                .orElseThrow(() ->
                        new UserNotFoundException("User not found"));

        var existingOrder = orderRepository
                .findByUser_IdAndIdempotencyKey(
                        user.getId(),
                        idempotencyKey
                );

        if (existingOrder.isPresent()) {
            log.info("Returning existing order for idempotency request, orderId={}", existingOrder.get().getId());
            return orderMapper.toResponseDto(existingOrder.get());
        }

        Cart cart = cartRepository.findByUser_Id(user.getId())
                .orElseThrow(() ->
                        new ConflictException("Your cart is empty"));

        if (cart.getItems().isEmpty()) {
            throw new ConflictException("Your cart is empty");
        }

        List<CartItem> cartItems = cart.getItems().stream()
                .sorted((first, second) ->
                        Long.compare(
                                first.getBook().getId(),
                                second.getBook().getId()
                        ))
                .toList();

        Order order = Order.create(
                user,
                idempotencyKey,
                LocalDateTime.now().plusMinutes(reservationMinutes)
        );

        for (CartItem cartItem : cartItems) {
            Long bookId = cartItem.getBook().getId();
            int quantity = cartItem.getQuantity();

            Book book = bookRepository.findByIdForUpdate(bookId)
                    .orElseThrow(() ->
                            new BookNotFoundException(
                                    String.format("Book not found: %d", bookId)
                            ));

            if (!book.isActive()) {
                throw new ConflictException(
                        String.format("Book is no longer available: %s", book.getTitle())
                );
            }

            book.reserveQuantity(quantity);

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