package com.example.backend_api.user.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.example.backend_api.user.dto.UserResponse;

@Repository
public class UserRepository {

    private final JdbcTemplate jdbcTemplate;

    public UserRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<UserResponse> findAll() {
        return jdbcTemplate.query(
            "SELECT id, email FROM users ORDER BY id",
            (resultSet, rowNum) -> new UserResponse(
                resultSet.getLong("id"),
                resultSet.getString("email")
            )
        );
    }

    public UserResponse insert(String email, String passwordHash) {
        return jdbcTemplate.queryForObject(
            "INSERT INTO users (email, password_hash) VALUES (?, ?) RETURNING id, email",
            (resultSet, rowNum) -> new UserResponse(
                resultSet.getLong("id"),
                resultSet.getString("email")
            ),
            email,
            passwordHash
        );
    }

    public Optional<UserCredentials> findCredentialsByEmail(String email) {
        List<UserCredentials> matches = jdbcTemplate.query(
            "SELECT id, email, password_hash FROM users WHERE email = ?",
            (resultSet, rowNum) -> new UserCredentials(
                resultSet.getLong("id"),
                resultSet.getString("email"),
                resultSet.getString("password_hash")
            ),
            email
        );
        return matches.stream().findFirst();
    }

    public record UserCredentials(Long id, String email, String passwordHash) {}
}
