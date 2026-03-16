package com.taskmanager.api.model;

import com.taskmanager.enums.Role;

public record UserResponse(
        Long id,
        String username,
        String email,
        Role role
) {
}
