package com.ebookstore.order.service;

import com.ebookstore.order.dto.response.OrderResponseDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface OrderService {

    OrderResponseDto checkout(String username, String idempotencyKey);

    Page<OrderResponseDto> getMyOrders(String username, Pageable pageable);

    OrderResponseDto getMyOrderById(String username, Long orderId);
}