package com.ebookstore.cart.repository;

import com.ebookstore.cart.entity.Cart;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CartRepository extends JpaRepository<Cart, Long> {

    @EntityGraph(attributePaths = {"items", "items.book"})
    Optional<Cart> findByUser_Id(Long userId);

    /**
     * Finds the cart and locks the row, so two cart updates don't overwrite each other.
     */
    @EntityGraph(attributePaths = {"items", "items.book"})
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select cart from Cart cart where cart.user.id = :userId")
    Optional<Cart> findByUser_IdForUpdate(@Param("userId") Long userId);
}