package com.example.backend_api.auth.service;

import java.time.Instant;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.example.backend_api.auth.dto.CurrentUserResponse;
import com.example.backend_api.auth.dto.LoginRequest;
import com.example.backend_api.auth.dto.LoginResponse;
import com.example.backend_api.auth.security.JwtService;
import com.example.backend_api.auth.security.RefreshTokenService;
import com.example.backend_api.user.repository.UserRepository;
import com.example.backend_api.user.repository.UserRepository.UserCredentials;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;

    public AuthService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        JwtService jwtService,
        RefreshTokenService refreshTokenService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
    }

    public AuthenticatedSession login(LoginRequest request) {
        UserCredentials user = userRepository.findCredentialsByEmail(request.email())
            .filter(candidate -> passwordEncoder.matches(
                request.password(), candidate.passwordHash()
            ))
            .orElseThrow(this::invalidCredentials);

        RefreshTokenService.IssuedRefreshToken refreshToken =
            refreshTokenService.issue(user.id());
        return createSession(
            user.id(),
            user.email(),
            refreshToken.token(),
            refreshToken.expiresAt()
        );
    }

    public Optional<AuthenticatedSession> refresh(String refreshToken) {
        RefreshTokenService.RotationResult rotation = refreshTokenService.rotate(refreshToken);
        if (!rotation.valid()) {
            return Optional.empty();
        }

        return Optional.of(createSession(
            rotation.userId(),
            rotation.email(),
            rotation.token(),
            rotation.expiresAt()
        ));
    }

    public void logout(String refreshToken) {
        refreshTokenService.revoke(refreshToken);
    }

    public CurrentUserResponse currentUser(String accessToken) {
        JwtService.UserIdentity identity = jwtService.parseToken(accessToken);
        return new CurrentUserResponse(identity.id(), identity.email());
    }

    private AuthenticatedSession createSession(
        Long userId,
        String email,
        String refreshToken,
        Instant refreshTokenExpiresAt
    ) {
        LoginResponse response = new LoginResponse(
            userId,
            email,
            jwtService.createToken(userId, email),
            "Bearer",
            JwtService.TOKEN_LIFETIME_SECONDS
        );
        return new AuthenticatedSession(response, refreshToken, refreshTokenExpiresAt);
    }

    private ResponseStatusException invalidCredentials() {
        return new ResponseStatusException(
            HttpStatus.UNAUTHORIZED,
            "電子郵件或密碼錯誤"
        );
    }

    public record AuthenticatedSession(
        LoginResponse loginResponse,
        String refreshToken,
        Instant refreshTokenExpiresAt
    ) {}
}
