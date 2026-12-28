package com.point.api.auth.web.dto;

import com.point.api.user.domain.User;

import java.time.Instant;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String name,
        String username,
        String email,
        String role,
        String instagramHandle,
        Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getUsername(), user.getEmail(),
                user.getRole().name(), user.getInstagramHandle(), user.getCreatedAt());
    }
}
