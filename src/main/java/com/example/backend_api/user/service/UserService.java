package com.example.backend_api.user.service;

import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.example.backend_api.user.dto.CreateUserRequest;
import com.example.backend_api.user.dto.UserResponse;
import com.example.backend_api.user.repository.UserRepository;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public List<UserResponse> listUsers() {
        return userRepository.findAll();
    }

    public UserResponse createUser(CreateUserRequest request) {
        String passwordHash = passwordEncoder.encode(request.password());
        return userRepository.insert(request.email(), passwordHash);
    }
}
