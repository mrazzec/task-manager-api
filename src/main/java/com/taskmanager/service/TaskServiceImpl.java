package com.taskmanager.service;

import com.taskmanager.api.model.CreateTaskRequest;
import com.taskmanager.api.model.PageTaskResponse;
import com.taskmanager.api.model.TaskResponse;
import com.taskmanager.api.model.UpdateTaskRequest;
import com.taskmanager.api.mapper.TaskMapper;
import com.taskmanager.entity.Task;
import com.taskmanager.entity.User;
import com.taskmanager.enums.Role;
import com.taskmanager.security.CurrentUser;
import com.taskmanager.enums.TaskPriority;
import com.taskmanager.enums.TaskStatus;
import com.taskmanager.exception.InvalidAssigneeException;
import com.taskmanager.exception.InvalidTaskException;
import com.taskmanager.exception.TaskAccessDeniedException;
import com.taskmanager.exception.ResourceNotFoundException;
import com.taskmanager.config.TaskMetrics;
import com.taskmanager.repository.TaskRepository;
import com.taskmanager.repository.TaskSpecification;
import com.taskmanager.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;

import java.util.Set;

@Service
public class TaskServiceImpl implements TaskService {

    private static final Logger log = LoggerFactory.getLogger(TaskServiceImpl.class);

    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final TaskMapper taskMapper;
    private final TaskMetrics taskMetrics;
    private final Validator validator;

    public TaskServiceImpl(TaskRepository taskRepository,
                           UserRepository userRepository,
                           TaskMapper taskMapper,
                           TaskMetrics taskMetrics,
                           Validator validator) {
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.taskMapper = taskMapper;
        this.taskMetrics = taskMetrics;
        this.validator = validator;
    }

    @Override
    @Transactional
    public TaskResponse createTask(CreateTaskRequest request, CurrentUser currentUser) {
        User author = userRepository.findById(currentUser.id())
                .orElseThrow(() -> new ResourceNotFoundException("User", currentUser.id()));

        User assignee = null;
        if (request.assigneeId() != null) {
            assignee = userRepository.findById(request.assigneeId())
                    .orElseThrow(() -> new InvalidAssigneeException(
                            "Assignee with id " + request.assigneeId() + " does not exist"));
        }

        Task task = Task.builder()
                .title(request.title())
                .description(request.description())
                .status(request.status() != null ? request.status() : TaskStatus.TODO)
                .priority(request.priority() != null ? request.priority() : TaskPriority.MEDIUM)
                .author(author)
                .assignee(assignee)
                .build();

        Task saved = taskRepository.save(task);
        taskMetrics.incrementCreated();
        log.debug("Task created: id={}, title={}", saved.getId(), saved.getTitle());
        return taskMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public TaskResponse getTaskById(Long id) {
        Task task = taskRepository.findWithAuthorAndAssigneeById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task", id));
        return taskMapper.toResponse(task);
    }

    @Override
    @Transactional
    public TaskResponse updateTask(Long id, UpdateTaskRequest request, CurrentUser currentUser) {
        Task task = findTaskOrThrow(id);
        validateOwnerOrAdmin(task, currentUser);

        if (request.title() != null) {
            if (request.title().isBlank()) {
                throw new InvalidTaskException("Title must not be blank");
            }
            task.setTitle(request.title());
        }
        if (request.description() != null) {
            task.setDescription(request.description());
        }
        if (request.status() != null) {
            task.setStatus(request.status());
        }
        if (request.priority() != null) {
            task.setPriority(request.priority());
        }
        if (Boolean.TRUE.equals(request.unassign())) {
            task.setAssignee(null);
        } else if (request.assigneeId() != null) {
            if (request.assigneeId() <= 0) {
                throw new InvalidAssigneeException("Assignee id must be positive");
            }
            User assignee = userRepository.findById(request.assigneeId())
                    .orElseThrow(() -> new InvalidAssigneeException(
                            "Assignee with id " + request.assigneeId() + " does not exist"));
            task.setAssignee(assignee);
        }

        Task updated = taskRepository.save(task);
        taskMetrics.incrementUpdated();
        log.debug("Task updated: id={}", id);
        return taskMapper.toResponse(updated);
    }

    @Override
    @Transactional
    public void deleteTask(Long id, CurrentUser currentUser) {
        Task task = findTaskOrThrow(id);
        validateOwnerOrAdmin(task, currentUser);
        taskRepository.delete(task);
        taskMetrics.incrementDeleted();
        log.debug("Task deleted: id={}", id);
    }

    @Override
    @Transactional(readOnly = true)
    public PageTaskResponse getTasks(TaskStatus status, Long assigneeId, Long authorId, Pageable pageable) {
        Specification<Task> spec = Specification
                .where(TaskSpecification.hasStatus(status))
                .and(TaskSpecification.hasAssigneeId(assigneeId))
                .and(TaskSpecification.hasAuthorId(authorId));

        Page<TaskResponse> page = taskRepository.findAllWithAuthorAndAssignee(spec, pageable)
                .map(taskMapper::toResponse);
        return PageTaskResponse.from(page);
    }

    private Task findTaskOrThrow(Long id) {
        return taskRepository.findWithAuthorAndAssigneeById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task", id));
    }

    private void validateOwnerOrAdmin(Task task, CurrentUser currentUser) {
        Set<ConstraintViolation<Task>> violations = validator.validate(task);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
        }
        boolean isAuthor = task.getAuthor().getId().equals(currentUser.id());
        boolean isAdmin = currentUser.role() == Role.ADMIN;

        if (!isAuthor && !isAdmin) {
            log.warn("Access denied for task {} by user {}", task.getId(), currentUser.username());
            throw new TaskAccessDeniedException("You don't have permission to modify this task");
        }
    }
}
