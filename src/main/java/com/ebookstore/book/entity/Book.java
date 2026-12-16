package com.ebookstore.book.entity;

import com.ebookstore.exception.ConflictException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "books")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Book {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 150)
    private String author;

    @Column(length = 2000)
    private String description;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private Integer totalQuantity;

    @Column(nullable = false)
    private Integer availableQuantity;

    @Column(nullable = false, length = 100)
    private String category;

    @Column(length = 500)
    private String coverImageUrl;

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Book(
            String title,
            String author,
            String description,
            BigDecimal price,
            Integer totalQuantity,
            String category,
            String coverImageUrl) {

        this.title = title;
        this.author = author;
        this.description = description;
        this.price = price;
        this.totalQuantity = totalQuantity;
        this.availableQuantity = totalQuantity;
        this.category = category;
        this.coverImageUrl = coverImageUrl;
        this.active = true;
    }

    public static Book create(
            String title,
            String author,
            String description,
            BigDecimal price,
            Integer totalQuantity,
            String category,
            String coverImageUrl
    ) {
        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("Book title is required");
        }
        if (author == null || author.trim().isEmpty()) {
            throw new IllegalArgumentException("Author name is required");
        }
        if (price == null || price.signum() <= 0) {
            throw new IllegalArgumentException("Book price must be greater than zero");
        }
        if (totalQuantity == null || totalQuantity < 0) {
            throw new IllegalArgumentException("Total quantity cannot be negative");
        }
        if (category == null || category.trim().isEmpty()) {
            throw new IllegalArgumentException("Book category is required");
        }

        return new Book(
                title.trim(),
                author.trim(),
                description,
                price,
                totalQuantity,
                category.trim(),
                coverImageUrl
        );
    }

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public boolean hasAvailableQuantity(int quantity) {
        return quantity > 0
                && availableQuantity != null
                && availableQuantity >= quantity;
    }

    public void reserveQuantity(int quantity) {
        if (!active) {
            throw new ConflictException(
                    String.format("Book is no longer available: %s", title)
            );
        }
        if (!hasAvailableQuantity(quantity)) {
            throw new ConflictException(
                    String.format("Insufficient quantity available for book: %s", title)
            );
        }
        availableQuantity -= quantity;
    }

    public void releaseQuantity(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity to release must be greater than zero");
        }
        if (totalQuantity == null
                || availableQuantity == null
                || availableQuantity + quantity > totalQuantity) {
            throw new ConflictException(
                    String.format("Released quantity exceeds total book quantity for book: %s", title)
            );
        }
        availableQuantity += quantity;
    }

    public void updateTotalQuantity(int newTotalQuantity) {
        if (newTotalQuantity < 0) {
            throw new IllegalArgumentException("Total quantity cannot be negative");
        }
        if (totalQuantity == null || availableQuantity == null) {
            throw new IllegalStateException("Book inventory has not been initialized");
        }

        int reservedQuantity = totalQuantity - availableQuantity;
        if (newTotalQuantity < reservedQuantity) {
            throw new ConflictException("Total quantity cannot be less than currently reserved quantity");
        }

        this.totalQuantity = newTotalQuantity;
        this.availableQuantity = newTotalQuantity - reservedQuantity;
    }

    public void updateDetails(
            String title,
            String author,
            String description,
            BigDecimal price,
            String category,
            String coverImageUrl) {

        this.title = title;
        this.author = author;
        this.description = description;
        this.price = price;
        this.category = category;
        this.coverImageUrl = coverImageUrl;
    }

    public void deactivate() {
        this.active = false;
    }
}