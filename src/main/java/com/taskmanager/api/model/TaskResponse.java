package com.taskmanager.api.model;

import com.taskmanager.enums.TaskPriority;
import com.taskmanager.enums.TaskStatus;

import java.time.LocalDateTime;

public record TaskResponse(
        Long id,
        String title,
        String description,
        TaskStatus status,
        TaskPriority priority,
        UserResponse author,
        UserResponse assignee,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
