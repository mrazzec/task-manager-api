package com.taskmanager.api.model;

import org.springframework.data.domain.Page;

import java.util.List;

public record PageTaskResponse(
        List<TaskResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {
    public static PageTaskResponse from(Page<TaskResponse> page) {
        return new PageTaskResponse(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast()
        );
    }
}
