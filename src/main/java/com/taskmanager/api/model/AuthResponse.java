package com.taskmanager.api.model;

public record AuthResponse(
        String token,
        String username,
        String role
) {
}
