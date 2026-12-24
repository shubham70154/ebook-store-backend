package com.ebookstore.cart.service.impl;

import com.ebookstore.auth.entity.User;
import com.ebookstore.auth.repository.UserRepository;
import com.ebookstore.book.entity.Book;
import com.ebookstore.book.repository.BookRepository;
import com.ebookstore.cart.dto.request.AddCartItemRequestDto;
import com.ebookstore.cart.dto.request.UpdateCartItemRequestDto;
import com.ebookstore.cart.dto.response.CartResponseDto;
import com.ebookstore.cart.entity.Cart;
import com.ebookstore.cart.entity.CartItem;
import com.ebookstore.cart.mapper.CartMapper;
import com.ebookstore.cart.repository.CartRepository;
import com.ebookstore.cart.service.CartService;
import com.ebookstore.exception.CartProcessException;
import com.ebookstore.exception.UserNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class CartServiceImpl implements CartService {

    private final CartRepository cartRepository;
    private final UserRepository userRepository;
    private final BookRepository bookRepository;
    private final CartMapper cartMapper;

    @Override
    @Transactional
    public CartResponseDto getCart(String username) {

        Cart cart = getOrCreateCartForUpdate(username);

        return cartMapper.toResponseDto(cart);
    }

    @Override
    @Transactional
    public CartResponseDto addItem(String username, AddCartItemRequestDto request) {

        Cart cart = getOrCreateCartForUpdate(username);

        Book book = bookRepository.findById(request.getBookId())
                .orElseThrow(() ->
                        new CartProcessException(
                                String.format("Book not found with id: %d", request.getBookId())
                        )
                );

        ensurePurchasable(
                book,
                (long) cart.quantityOf(book.getId()) + request.getQuantity()
        );

        cart.addBook(book, request.getQuantity());

        cartRepository.saveAndFlush(cart);
        log.info("Added item to cart for user={}, bookId={}, quantity={}", username, book.getId(), request.getQuantity());

        return cartMapper.toResponseDto(cart);
    }

    @Override
    @Transactional
    public CartResponseDto updateItemQuantity(
            String username,
            Long itemId,
            UpdateCartItemRequestDto request) {

        Cart cart = getOrCreateCartForUpdate(username);

        CartItem cartItem = findItemOrThrow(cart, itemId);

        ensurePurchasable(cartItem.getBook(), request.getQuantity());

        cartItem.updateQuantity(request.getQuantity());
        cart.touch();
        log.info("Updated cart item for user={}, itemId={}, quantity={}", username, itemId, request.getQuantity());

        return cartMapper.toResponseDto(cart);
    }

    @Override
    @Transactional
    public void removeItem(String username, Long itemId) {

        Cart cart = getOrCreateCartForUpdate(username);

        cart.removeItem(findItemOrThrow(cart, itemId));
        log.info("Removed cart item for user={}, itemId={}", username, itemId);
    }

    @Override
    @Transactional
    public void clearCart(String username) {

        Cart cart = getOrCreateCartForUpdate(username);

        cart.clearItems();
        log.info("Cleared cart for user={}", username);
    }

    private Cart getOrCreateCartForUpdate(String username) {

        User user = userRepository.findByUsernameForUpdate(username)
                .orElseThrow(() ->
                        new UserNotFoundException(
                                String.format("User not found: %s", username)
                        )
                );

        return cartRepository.findByUser_IdForUpdate(user.getId())
                .orElseGet(() ->
                        cartRepository.saveAndFlush(Cart.createFor(user))
                );
    }

    private CartItem findItemOrThrow(Cart cart, Long itemId) {
        return cart.findItem(itemId)
                .orElseThrow(() ->
                        new CartProcessException(
                                String.format("Cart item not found with id: %d", itemId)
                        ));
    }

    /**
     * A book can be put in the cart only if it is active and the requested total
     * quantity is currently in stock.
     */
    private void ensurePurchasable(Book book, long quantity) {

        if (!book.isActive()) {
            throw new CartProcessException(
                    "This book is currently unavailable"
            );
        }

        if (quantity > Integer.MAX_VALUE
                || quantity < 1
                || !book.hasAvailableQuantity((int) quantity)) {
            throw new CartProcessException(
                    String.format(
                            "Insufficient stock: (available: %d)",
                            book.getAvailableQuantity()
                    )
            );
        }
    }
}