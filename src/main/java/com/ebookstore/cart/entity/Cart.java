package com.ebookstore.cart.entity;

import com.ebookstore.auth.entity.User;
import com.ebookstore.book.entity.Book;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Entity
@Table(
        name = "carts",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_cart_user",
                        columnNames = "user_id"
                )
        },
        indexes = {
                @Index(name = "idx_cart_user_id", columnList = "user_id")
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Cart {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @OneToMany(
            mappedBy = "cart",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    @OrderBy("id ASC")
    private List<CartItem> items = new ArrayList<>();

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    private Cart(User user) {
        this.user = user;
    }

    public static Cart createFor(User user) {
        return new Cart(user);
    }

    public void addBook(Book book, int quantity) {

        Optional<CartItem> existingItem = findItemForBook(book.getId());

        if (existingItem.isPresent()) {
            CartItem item = existingItem.get();
            item.updateQuantity(item.getQuantity() + quantity);
        } else {
            CartItem newItem = new CartItem(this, book, quantity);
            items.add(newItem);
        }

        touch();
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    /**
     * @return quantity of the given book already in the cart, or 0 if absent.
     */
    public int quantityOf(Long bookId) {
        return findItemForBook(bookId)
                .map(CartItem::getQuantity)
                .orElse(0);
    }

    public Optional<CartItem> findItem(Long itemId) {
        return items.stream()
                .filter(item -> item.getId() != null
                        && item.getId().equals(itemId))
                .findFirst();
    }

    private Optional<CartItem> findItemForBook(Long bookId) {
        return items.stream()
                .filter(item -> item.getBook().getId().equals(bookId))
                .findFirst();
    }

    public void removeItem(CartItem item) {
        items.remove(item);
        touch();
    }

    public void clearItems() {
        items.clear();
        touch();
    }

    public void touch() {
        updatedAt = LocalDateTime.now();
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
    }
}