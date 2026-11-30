package com.ebookstore.order.service.checkout;

import com.ebookstore.auth.entity.User;
import com.ebookstore.cart.entity.Cart;
import com.ebookstore.cart.repository.CartRepository;
import com.ebookstore.exception.ConflictException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CheckoutCartLoader {

    private final CartRepository cartRepository;

    public Cart loadCart(User user) {
        Cart cart = cartRepository.findByUser_Id(user.getId())
                .orElseThrow(() ->
                        new ConflictException("Your cart is empty"));

        if (cart.getItems().isEmpty()) {
            throw new ConflictException("Your cart is empty");
        }

        return cart;
    }
}
