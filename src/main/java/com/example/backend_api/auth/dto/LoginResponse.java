package com.example.backend_api.auth.dto;

public record LoginResponse(
    Long id,
    String email,
    String accessToken,
    String tokenType,
    long expiresInSeconds
) {}
