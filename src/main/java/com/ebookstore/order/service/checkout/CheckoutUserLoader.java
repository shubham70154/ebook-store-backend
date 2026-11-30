package com.ebookstore.order.service.checkout;

import com.ebookstore.auth.entity.User;
import com.ebookstore.auth.repository.UserRepository;
import com.ebookstore.exception.UserNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CheckoutUserLoader {

    private final UserRepository userRepository;

    public User loadUserForCheckout(String username) {
        return userRepository.findByUsernameForUpdate(username)
                .orElseThrow(() ->
                        new UserNotFoundException("User not found"));
    }
}

