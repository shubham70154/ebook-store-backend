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
import com.ebookstore.exception.CartProcessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartServiceImplTest {

    @Mock
    private CartRepository cartRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private BookRepository bookRepository;
    @Mock
    private CartMapper cartMapper;
    @Mock
    private User user;
    @Mock
    private Cart cart;
    @Mock
    private Book book;
    @Mock
    private CartItem cartItem;
    @Mock
    private CartResponseDto response;

    @Test
    void shouldAddItemWhenRequestedQuantityIsAvailable() {
        AddCartItemRequestDto request = new AddCartItemRequestDto();
        request.setBookId(20L);
        request.setQuantity(2);

        when(userRepository.findByUsernameForUpdate("customer")).thenReturn(Optional.of(user));
        when(user.getId()).thenReturn(1L);
        when(cartRepository.findByUser_IdForUpdate(1L)).thenReturn(Optional.of(cart));
        when(bookRepository.findById(20L)).thenReturn(Optional.of(book));
        when(book.isActive()).thenReturn(true);
        when(book.getId()).thenReturn(20L);
        when(cart.quantityOf(20L)).thenReturn(0);
        when(book.hasAvailableQuantity(2)).thenReturn(true);
        when(cartMapper.toResponseDto(cart)).thenReturn(response);

        CartServiceImpl service = buildService();

        service.addItem("customer", request);

        verify(cart).addBook(book, 2);
        verify(cartRepository).saveAndFlush(cart);
    }

    @Test
    void shouldRejectItemWhenStockIsInsufficient() {
        AddCartItemRequestDto request = new AddCartItemRequestDto();
        request.setBookId(20L);
        request.setQuantity(5);

        when(userRepository.findByUsernameForUpdate("customer")).thenReturn(Optional.of(user));
        when(user.getId()).thenReturn(1L);
        when(cartRepository.findByUser_IdForUpdate(1L)).thenReturn(Optional.of(cart));
        when(bookRepository.findById(20L)).thenReturn(Optional.of(book));
        when(book.isActive()).thenReturn(true);
        when(book.getId()).thenReturn(20L);
        when(cart.quantityOf(20L)).thenReturn(0);
        when(book.hasAvailableQuantity(5)).thenReturn(false);

        CartServiceImpl service = buildService();

        assertThrows(CartProcessException.class,
                () -> service.addItem("customer", request));
    }

    @Test
    void shouldUpdateCartItemQuantityWhenStockIsAvailable() {
        UpdateCartItemRequestDto request = new UpdateCartItemRequestDto();
        request.setQuantity(3);

        when(userRepository.findByUsernameForUpdate("customer")).thenReturn(Optional.of(user));
        when(user.getId()).thenReturn(1L);
        when(cartRepository.findByUser_IdForUpdate(1L)).thenReturn(Optional.of(cart));
        when(cart.findItem(10L)).thenReturn(Optional.of(cartItem));
        when(cartItem.getBook()).thenReturn(book);
        when(book.isActive()).thenReturn(true);
        when(book.hasAvailableQuantity(3)).thenReturn(true);
        when(cartMapper.toResponseDto(cart)).thenReturn(response);

        CartServiceImpl service = buildService();

        service.updateItemQuantity("customer", 10L, request);

        verify(cartItem).updateQuantity(3);
        verify(cart).touch();
    }

    private CartServiceImpl buildService() {
        return new CartServiceImpl(
                cartRepository,
                userRepository,
                bookRepository,
                cartMapper
        );
    }
}

