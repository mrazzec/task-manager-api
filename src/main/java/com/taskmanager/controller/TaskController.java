package com.taskmanager.controller;

import com.taskmanager.api.model.CreateTaskRequest;
import com.taskmanager.api.model.PageTaskResponse;
import com.taskmanager.api.model.TaskResponse;
import com.taskmanager.api.model.UpdateTaskRequest;
import com.taskmanager.enums.TaskStatus;
import com.taskmanager.security.CurrentUser;
import com.taskmanager.security.AuthenticatedUser;
import com.taskmanager.service.TaskService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/tasks")
@PreAuthorize("hasAnyRole('USER', 'ADMIN')")
public class TaskController {

    private static final Logger log = LoggerFactory.getLogger(TaskController.class);

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @PostMapping
    public ResponseEntity<TaskResponse> createTask(
            @Valid @RequestBody CreateTaskRequest request,
            @AuthenticatedUser CurrentUser user) {
        log.info("Creating task '{}' by user {}", request.title(), user.username());
        TaskResponse response = taskService.createTask(request, user);
        log.info("Task created with id: {}", response.id());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<TaskResponse> getTask(@PathVariable Long id) {
        log.debug("Fetching task by id: {}", id);
        TaskResponse response = taskService.getTaskById(id);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}")
    public ResponseEntity<TaskResponse> updateTask(
            @PathVariable Long id,
            @Valid @RequestBody UpdateTaskRequest request,
            @AuthenticatedUser CurrentUser user) {
        log.info("Updating task {} by user {}", id, user.username());
        TaskResponse response = taskService.updateTask(id, request, user);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTask(
            @PathVariable Long id,
            @AuthenticatedUser CurrentUser user) {
        log.info("Deleting task {} by user {}", id, user.username());
        taskService.deleteTask(id, user);
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    public ResponseEntity<PageTaskResponse> getTasks(
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) Long assigneeId,
            @RequestParam(required = false) Long authorId,
            Pageable pageable) {
        log.debug("Listing tasks with filters: status={}, assigneeId={}, authorId={}", status, assigneeId, authorId);
        PageTaskResponse response = taskService.getTasks(status, assigneeId, authorId, pageable);
        return ResponseEntity.ok(response);
    }

}
