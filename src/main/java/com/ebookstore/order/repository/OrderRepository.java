package com.ebookstore.order.repository;

import com.ebookstore.order.constant.OrderStatus;
import com.ebookstore.order.entity.Order;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    Optional<Order> findByUser_IdAndIdempotencyKey(
            Long userId,
            String idempotencyKey
    );

    @EntityGraph(attributePaths = "items")
    Page<Order> findByUser_IdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    @EntityGraph(attributePaths = "items")
    Optional<Order> findByIdAndUser_Id(Long orderId, Long userId);

    /**
     * Finds the user's order and locks the row. Used in payment.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = "items")
    @Query("""
            SELECT o FROM Order o
            WHERE o.id = :orderId
            AND o.user.id = :userId
            """)
    Optional<Order> findByIdAndUser_IdForUpdate(
            @Param("orderId") Long orderId,
            @Param("userId") Long userId
    );

    /**
     * Finds unpaid orders that are past their expiry time and locks them.
     * Used by the expiry scheduler.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = "items")
    @Query("""
            SELECT o FROM Order o
            WHERE o.status = :status
            AND o.reservationExpiresAt <= :now
            ORDER BY o.reservationExpiresAt ASC
            """)
    List<Order> findExpiredPendingOrdersForUpdate(
            @Param("status") OrderStatus status,
            @Param("now") LocalDateTime now
    );
}