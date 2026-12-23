package com.ebookstore.auth.service.impl;

import com.ebookstore.auth.dto.request.RegisterRequestDto;
import com.ebookstore.auth.dto.response.UserResponseDto;
import com.ebookstore.auth.entity.User;
import com.ebookstore.auth.mapper.UserMapper;
import com.ebookstore.auth.repository.UserRepository;
import com.ebookstore.auth.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;


    @Override
    public UserResponseDto register(RegisterRequestDto request) {


        return UserResponseDto.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .build();

    }

}