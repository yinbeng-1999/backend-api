package com.example.backend_api.auth.api;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.example.backend_api.auth.dto.CurrentUserResponse;
import com.example.backend_api.auth.dto.LoginRequest;
import com.example.backend_api.auth.dto.LoginResponse;
import com.example.backend_api.auth.service.AuthService;
import com.example.backend_api.auth.service.AuthService.AuthenticatedSession;

import io.jsonwebtoken.JwtException;
import jakarta.validation.Valid;

@RestController
public class AuthController {

    private final AuthService authService;
    private final boolean refreshCookieSecure;

    public AuthController(
        AuthService authService,
        @Value("${app.refresh-cookie.secure:false}") boolean refreshCookieSecure
    ) {
        this.authService = authService;
        this.refreshCookieSecure = refreshCookieSecure;
    }

    @PostMapping("/api/auth/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthenticatedSession session = authService.login(request);
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE, refreshCookie(
                session.refreshToken(),
                Duration.between(java.time.Instant.now(), session.refreshTokenExpiresAt())
            ).toString())
            .body(session.loginResponse());
    }

    @PostMapping("/api/auth/refresh")
    public ResponseEntity<LoginResponse> refresh(
        @CookieValue(value = "refresh_token", required = false) String refreshToken
    ) {
        return authService.refresh(refreshToken)
            .map(session -> ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie(
                    session.refreshToken(),
                    Duration.between(java.time.Instant.now(), session.refreshTokenExpiresAt())
                ).toString())
                .body(session.loginResponse()))
            .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.SET_COOKIE, clearRefreshCookie().toString())
                .build());
    }

    @PostMapping("/api/auth/logout")
    public ResponseEntity<Void> logout(
        @CookieValue(value = "refresh_token", required = false) String refreshToken
    ) {
        authService.logout(refreshToken);
        return ResponseEntity.noContent()
            .header(HttpHeaders.SET_COOKIE, clearRefreshCookie().toString())
            .build();
    }

    @GetMapping("/api/auth/me")
    public CurrentUserResponse currentUser(
        @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw unauthorizedToken();
        }

        try {
            return authService.currentUser(authorization.substring("Bearer ".length()));
        } catch (JwtException | NumberFormatException exception) {
            throw unauthorizedToken();
        }
    }

    private ResponseStatusException unauthorizedToken() {
        return new ResponseStatusException(
            HttpStatus.UNAUTHORIZED,
            "登入憑證無效或已過期"
        );
    }

    private ResponseCookie refreshCookie(String token, Duration maxAge) {
        return ResponseCookie.from("refresh_token", token)
            .httpOnly(true)
            .secure(refreshCookieSecure)
            .sameSite("Lax")
            .path("/api/auth")
            .maxAge(maxAge)
            .build();
    }

    private ResponseCookie clearRefreshCookie() {
        return ResponseCookie.from("refresh_token", "")
            .httpOnly(true)
            .secure(refreshCookieSecure)
            .sameSite("Lax")
            .path("/api/auth")
            .maxAge(Duration.ZERO)
            .build();
    }
}
