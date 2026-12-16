package com.ebookstore.order.service;

import com.ebookstore.book.entity.Book;
import com.ebookstore.order.entity.Order;

public interface StockReservationService {

    Book reserve(Long bookId, int quantity);

    void release(Order order);
}

