package com.taskmanager.service;

import com.taskmanager.api.model.TaskResponse;
import com.taskmanager.api.model.UserResponse;
import com.taskmanager.api.mapper.TaskMapper;
import com.taskmanager.entity.Task;
import com.taskmanager.entity.User;
import com.taskmanager.enums.Role;
import com.taskmanager.security.CurrentUser;
import com.taskmanager.enums.TaskPriority;
import com.taskmanager.enums.TaskStatus;
import com.taskmanager.exception.TaskAccessDeniedException;
import com.taskmanager.exception.ResourceNotFoundException;
import com.taskmanager.config.TaskMetrics;
import com.taskmanager.repository.TaskRepository;
import com.taskmanager.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TaskMapper taskMapper;

    @Mock
    private TaskMetrics taskMetrics;

    @InjectMocks
    private TaskServiceImpl taskService;

    private User author;
    private User otherUser;
    private User admin;
    private Task task;
    private TaskResponse taskResponse;

    @BeforeEach
    void setUp() {
        author = User.builder()
                .id(1L)
                .username("author")
                .email("author@test.com")
                .password("encoded")
                .role(Role.USER)
                .build();

        otherUser = User.builder()
                .id(2L)
                .username("other")
                .email("other@test.com")
                .password("encoded")
                .role(Role.USER)
                .build();

        admin = User.builder()
                .id(3L)
                .username("admin")
                .email("admin@test.com")
                .password("encoded")
                .role(Role.ADMIN)
                .build();

        task = Task.builder()
                .id(1L)
                .title("Test Task")
                .description("Test Description")
                .status(TaskStatus.TODO)
                .priority(TaskPriority.MEDIUM)
                .author(author)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        UserResponse authorResponse = new UserResponse(1L, "author", "author@test.com", Role.USER);
        taskResponse = new TaskResponse(1L, "Test Task", "Test Description", TaskStatus.TODO, TaskPriority.MEDIUM,
                authorResponse, null, LocalDateTime.now(), LocalDateTime.now());
    }

    private static CurrentUser currentUser(User user) {
        return new CurrentUser(user.getId(), user.getUsername(), user.getRole());
    }

    @Nested
    @DisplayName("Create Task")
    class CreateTaskTests {

        @Test
        @DisplayName("Should create task with default status and priority")
        void shouldCreateTaskWithDefaults() {
            var request = new com.taskmanager.api.model.CreateTaskRequest("New Task", "Description", null, null, null);

            when(userRepository.findById(1L)).thenReturn(Optional.of(author));
            when(taskRepository.save(any(Task.class))).thenReturn(task);
            when(taskMapper.toResponse(any(Task.class))).thenReturn(taskResponse);

            TaskResponse response = taskService.createTask(request, currentUser(author));

            assertThat(response).isNotNull();
            assertThat(response.title()).isEqualTo("Test Task");
            assertThat(response.author()).isNotNull();
            assertThat(response.author().username()).isEqualTo("author");
            verify(taskRepository).save(any(Task.class));
        }

        @Test
        @DisplayName("Should create task with assignee")
        void shouldCreateTaskWithAssignee() {
            var request = new com.taskmanager.api.model.CreateTaskRequest("New Task", null, null, null, 2L);

            Task taskWithAssignee = Task.builder()
                    .id(1L)
                    .title("New Task")
                    .status(TaskStatus.TODO)
                    .priority(TaskPriority.MEDIUM)
                    .author(author)
                    .assignee(otherUser)
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();

            UserResponse assigneeResponse = new UserResponse(2L, "other", "other@test.com", Role.USER);
            TaskResponse responseWithAssignee = new TaskResponse(1L, "New Task", null, TaskStatus.TODO, TaskPriority.MEDIUM,
                    new UserResponse(1L, "author", "author@test.com", Role.USER), assigneeResponse,
                    LocalDateTime.now(), LocalDateTime.now());

            when(userRepository.findById(1L)).thenReturn(Optional.of(author));
            when(userRepository.findById(2L)).thenReturn(Optional.of(otherUser));
            when(taskRepository.save(any(Task.class))).thenReturn(taskWithAssignee);
            when(taskMapper.toResponse(any(Task.class))).thenReturn(responseWithAssignee);

            TaskResponse response = taskService.createTask(request, currentUser(author));

            assertThat(response).isNotNull();
            assertThat(response.assignee()).isNotNull();
            assertThat(response.assignee().username()).isEqualTo("other");
        }
    }

    @Nested
    @DisplayName("Get Task")
    class GetTaskTests {

        @Test
        @DisplayName("Should return task by ID")
        void shouldReturnTaskById() {
            when(taskRepository.findWithAuthorAndAssigneeById(1L)).thenReturn(Optional.of(task));
            when(taskMapper.toResponse(task)).thenReturn(taskResponse);

            TaskResponse response = taskService.getTaskById(1L);

            assertThat(response).isNotNull();
            assertThat(response.id()).isEqualTo(1L);
            assertThat(response.title()).isEqualTo("Test Task");
        }

        @Test
        @DisplayName("Should throw exception when task not found")
        void shouldThrowWhenTaskNotFound() {
            when(taskRepository.findWithAuthorAndAssigneeById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> taskService.getTaskById(999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("999");
        }
    }

    @Nested
    @DisplayName("Update Task")
    class UpdateTaskTests {

        @Test
        @DisplayName("Author should be able to update their task")
        void authorShouldUpdateTask() {
            var request = new com.taskmanager.api.model.UpdateTaskRequest("Updated Title", null, TaskStatus.IN_PROGRESS, null, null, null);

            when(taskRepository.findWithAuthorAndAssigneeById(1L)).thenReturn(Optional.of(task));
            when(taskRepository.save(any(Task.class))).thenReturn(task);
            when(taskMapper.toResponse(any(Task.class))).thenReturn(taskResponse);

            TaskResponse response = taskService.updateTask(1L, request, currentUser(author));

            assertThat(response).isNotNull();
            verify(taskRepository).save(any(Task.class));
        }

        @Test
        @DisplayName("Admin should be able to update any task")
        void adminShouldUpdateAnyTask() {
            var request = new com.taskmanager.api.model.UpdateTaskRequest("Admin Updated", null, null, null, null, null);

            when(taskRepository.findWithAuthorAndAssigneeById(1L)).thenReturn(Optional.of(task));
            when(taskRepository.save(any(Task.class))).thenReturn(task);
            when(taskMapper.toResponse(any(Task.class))).thenReturn(taskResponse);

            TaskResponse response = taskService.updateTask(1L, request, currentUser(admin));

            assertThat(response).isNotNull();
            verify(taskRepository).save(any(Task.class));
        }

        @Test
        @DisplayName("Non-author non-admin should be denied update")
        void nonAuthorShouldBeDeniedUpdate() {
            var request = new com.taskmanager.api.model.UpdateTaskRequest("Unauthorized Update", null, null, null, null, null);

            when(taskRepository.findWithAuthorAndAssigneeById(1L)).thenReturn(Optional.of(task));

            assertThatThrownBy(() -> taskService.updateTask(1L, request, currentUser(otherUser)))
                    .isInstanceOf(TaskAccessDeniedException.class);
        }
    }

    @Nested
    @DisplayName("Delete Task")
    class DeleteTaskTests {

        @Test
        @DisplayName("Author should be able to delete their task")
        void authorShouldDeleteTask() {
            when(taskRepository.findWithAuthorAndAssigneeById(1L)).thenReturn(Optional.of(task));

            taskService.deleteTask(1L, currentUser(author));

            verify(taskRepository).delete(task);
        }

        @Test
        @DisplayName("Non-author should be denied delete")
        void nonAuthorShouldBeDeniedDelete() {
            when(taskRepository.findWithAuthorAndAssigneeById(1L)).thenReturn(Optional.of(task));

            assertThatThrownBy(() -> taskService.deleteTask(1L, currentUser(otherUser)))
                    .isInstanceOf(TaskAccessDeniedException.class);
        }

        @Test
        @DisplayName("Admin should be able to delete any task")
        void adminShouldDeleteAnyTask() {
            when(taskRepository.findWithAuthorAndAssigneeById(1L)).thenReturn(Optional.of(task));

            taskService.deleteTask(1L, currentUser(admin));

            verify(taskRepository).delete(task);
        }
    }

    @Nested
    @DisplayName("Get Tasks (paginated)")
    class GetTasksTests {

        @Test
        @DisplayName("Should return paginated tasks")
        void shouldReturnPaginatedTasks() {
            Pageable pageable = PageRequest.of(0, 20);
            when(taskRepository.findAllWithAuthorAndAssignee(any(Specification.class), eq(pageable)))
                    .thenReturn(new PageImpl<>(List.of(task), pageable, 1));
            when(taskMapper.toResponse(task)).thenReturn(taskResponse);

            var result = taskService.getTasks(null, null, null, pageable);

            assertThat(result).isNotNull();
            assertThat(result.content()).hasSize(1);
            assertThat(result.content().get(0).title()).isEqualTo("Test Task");
            assertThat(result.totalElements()).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("Update Task - unassign")
    class UpdateTaskUnassignTests {

        @Test
        @DisplayName("Author should unassign task via update with unassign=true")
        void authorShouldUnassignViaUpdate() {
            Task taskWithAssignee = Task.builder()
                    .id(1L)
                    .title("Task")
                    .status(TaskStatus.TODO)
                    .priority(TaskPriority.MEDIUM)
                    .author(author)
                    .assignee(otherUser)
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();

            TaskResponse unassignedResponse = new TaskResponse(1L, "Task", null, TaskStatus.TODO, TaskPriority.MEDIUM,
                    new UserResponse(1L, "author", "author@test.com", Role.USER), null,
                    LocalDateTime.now(), LocalDateTime.now());

            var request = new com.taskmanager.api.model.UpdateTaskRequest(null, null, null, null, null, true);

            when(taskRepository.findWithAuthorAndAssigneeById(1L)).thenReturn(Optional.of(taskWithAssignee));
            when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));
            when(taskMapper.toResponse(any(Task.class))).thenReturn(unassignedResponse);

            TaskResponse response = taskService.updateTask(1L, request, currentUser(author));

            assertThat(response).isNotNull();
            assertThat(response.assignee()).isNull();
            verify(taskRepository).save(argThat(t -> t.getAssignee() == null));
        }
    }
}
