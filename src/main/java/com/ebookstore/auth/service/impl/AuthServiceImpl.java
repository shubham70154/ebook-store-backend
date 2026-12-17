package com.ebookstore.auth.service.impl;

import com.ebookstore.auth.constant.RoleName;
import com.ebookstore.auth.dto.request.RegisterRequestDto;
import com.ebookstore.auth.dto.response.UserResponseDto;
import com.ebookstore.auth.entity.Role;
import com.ebookstore.auth.entity.User;
import com.ebookstore.auth.mapper.UserMapper;
import com.ebookstore.auth.repository.RoleRepository;
import com.ebookstore.auth.repository.UserRepository;
import com.ebookstore.auth.service.AuthService;
import com.ebookstore.exception.ConflictException;
import com.ebookstore.exception.ResourceNotFoundException;
import com.ebookstore.exception.UserNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public UserResponseDto register(RegisterRequestDto request) {

        validateDuplicateUser(request);

        Role customerRole = roleRepository
                .findByName(RoleName.CUSTOMER)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "CUSTOMER role is not configured"
                        )
                );

        // Encode password in the service.
        String encodedPassword =
                passwordEncoder.encode(request.getPassword());

        // Create the customer through the entity factory method.
        User user = User.createCustomer(
                request.getUsername(),
                request.getEmail(),
                encodedPassword,
                customerRole
        );

        User savedUser;
        try {
            savedUser = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            log.warn("Registration race detected for username or email", exception);
            throw new ConflictException(
                    "Username or email is already registered"
            );
        }

        UserResponseDto response = userMapper.toResponseDto(savedUser);
        log.info("Registered customer: {}", savedUser.getUsername());
        return response;
    }

    private void validateDuplicateUser(RegisterRequestDto request) {

        String username = request.getUsername().trim();
        String email = request.getEmail().trim().toLowerCase();

        if (userRepository.existsByUsername(username)) {
            log.warn("Registration rejected: username already exists");
            throw new ConflictException(
                    "Username is already registered"
            );
        }

        if (userRepository.existsByEmail(email)) {
            log.warn("Registration rejected: email already exists");
            throw new ConflictException(
                    "Email is already registered"
            );
        }
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponseDto getCurrentUser(String username) {

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> {
                    log.warn("Current user lookup failed: username not found");
                    return new UserNotFoundException(
                            String.format("User not found with username: %s", username)
                    );
                });

        return userMapper.toResponseDto(user);
    }
}