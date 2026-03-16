package com.taskmanager.security;

import com.taskmanager.enums.Role;

public record CurrentUser(
        Long id,
        String username,
        Role role
) {
}
