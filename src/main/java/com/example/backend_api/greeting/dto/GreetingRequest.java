package com.example.backend_api.greeting.dto;

import jakarta.validation.constraints.NotBlank;

public record GreetingRequest(@NotBlank String name) {}
