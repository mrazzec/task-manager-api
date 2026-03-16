package com.taskmanager.service;

import com.taskmanager.api.model.CreateTaskRequest;
import com.taskmanager.api.model.PageTaskResponse;
import com.taskmanager.api.model.TaskResponse;
import com.taskmanager.api.model.UpdateTaskRequest;
import com.taskmanager.security.CurrentUser;
import com.taskmanager.enums.TaskStatus;
import org.springframework.data.domain.Pageable;

public interface TaskService {

    TaskResponse createTask(CreateTaskRequest request, CurrentUser currentUser);

    TaskResponse getTaskById(Long id);

    TaskResponse updateTask(Long id, UpdateTaskRequest request, CurrentUser currentUser);

    void deleteTask(Long id, CurrentUser currentUser);

    PageTaskResponse getTasks(TaskStatus status, Long assigneeId, Long authorId, Pageable pageable);
}
