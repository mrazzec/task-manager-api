package com.taskmanager.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskmanager.api.model.CreateTaskRequest;
import com.taskmanager.api.model.LoginRequest;
import com.taskmanager.api.model.RegisterRequest;
import com.taskmanager.api.model.UpdateTaskRequest;
import com.taskmanager.entity.User;
import com.taskmanager.enums.Role;
import com.taskmanager.enums.TaskPriority;
import com.taskmanager.enums.TaskStatus;
import com.taskmanager.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(com.taskmanager.TestcontainersConfig.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
@DisplayName("Task Controller Integration Tests")
class TaskControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String authorToken;
    private String otherUserToken;
    private String adminToken;
    private Long createdTaskId;
    private Long otherUserId;

    @BeforeEach
    void setUp() throws Exception {
        registerAndLoginUsers();
    }

    private void registerAndLoginUsers() throws Exception {
        registerUser("author", "author@test.com", "password1");
        registerUser("otheruser", "other@test.com", "password1");
        createAdminUser();

        authorToken = login("author", "password1");
        otherUserToken = login("otheruser", "password1");
        adminToken = login("adminuser", "password1");

        otherUserId = userRepository.findByUsername("otheruser")
                .map(User::getId)
                .orElseThrow();
    }

    private void createAdminUser() {
        if (userRepository.findByUsername("adminuser").isEmpty()) {
            var admin = User.builder()
                    .username("adminuser")
                    .email("admin@test.com")
                    .password(passwordEncoder.encode("password1"))
                    .role(Role.ADMIN)
                    .build();
            userRepository.save(admin);
        }
    }

    private void registerUser(String username, String email, String password) throws Exception {
        var request = new RegisterRequest(username, email, password);
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());
    }

    private String login(String username, String password) throws Exception {
        var request = new LoginRequest(username, password);
        var result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andReturn();
        var json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asText();
    }

    private ResultActions createTaskAsAuthor() throws Exception {
        var request = new CreateTaskRequest("Integration Test Task", "Created by author", TaskStatus.TODO, TaskPriority.HIGH, null);
        var result = mockMvc.perform(post("/api/v1/tasks")
                        .header("Authorization", "Bearer " + authorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.title").value("Integration Test Task"))
                .andExpect(jsonPath("$.author.username").value("author"));
        createdTaskId = objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("id").asLong();
        return result;
    }

    @Nested
    @DisplayName("Create Task")
    class CreateTaskTests {

        @Test
        @DisplayName("Should create task when authenticated")
        void shouldCreateTask() throws Exception {
            createTaskAsAuthor();
        }

        @Test
        @DisplayName("Should reject create task without auth")
        void shouldRejectCreateWithoutAuth() throws Exception {
            var request = new CreateTaskRequest("Unauthorized Task", null, null, null, null);
            mockMvc.perform(post("/api/v1/tasks")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Should create task with assignee")
        void shouldCreateTaskWithAssignee() throws Exception {
            var request = new CreateTaskRequest("Task with assignee", null, null, null, otherUserId);
            mockMvc.perform(post("/api/v1/tasks")
                            .header("Authorization", "Bearer " + authorToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.assignee").exists());
        }
    }

    @Nested
    @DisplayName("Get Task")
    class GetTaskTests {

        @Test
        @DisplayName("Should get task by ID when authenticated")
        void shouldGetTaskById() throws Exception {
            createTaskAsAuthor();
            mockMvc.perform(get("/api/v1/tasks/" + createdTaskId)
                            .header("Authorization", "Bearer " + authorToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(createdTaskId))
                    .andExpect(jsonPath("$.title").value("Integration Test Task"));
        }

        @Test
        @DisplayName("Should return 404 for non-existent task")
        void shouldReturn404ForNonExistentTask() throws Exception {
            mockMvc.perform(get("/api/v1/tasks/99999")
                            .header("Authorization", "Bearer " + authorToken))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("Any authenticated user can view any task")
        void anyUserCanViewTask() throws Exception {
            createTaskAsAuthor();
            mockMvc.perform(get("/api/v1/tasks/" + createdTaskId)
                            .header("Authorization", "Bearer " + otherUserToken))
                    .andExpect(status().isOk());
        }
    }

    @Nested
    @DisplayName("Update Task")
    class UpdateTaskTests {

        @Test
        @DisplayName("Author should update their task")
        void authorShouldUpdateTask() throws Exception {
            createTaskAsAuthor();
            var request = new UpdateTaskRequest("Updated Title", null, TaskStatus.IN_PROGRESS, null, null, null);
            mockMvc.perform(put("/api/v1/tasks/" + createdTaskId)
                            .header("Authorization", "Bearer " + authorToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.title").value("Updated Title"))
                    .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        }

        @Test
        @DisplayName("Non-author should be denied update")
        void nonAuthorShouldBeDeniedUpdate() throws Exception {
            createTaskAsAuthor();
            var request = new UpdateTaskRequest("Hacked Title", null, null, null, null, null);
            mockMvc.perform(put("/api/v1/tasks/" + createdTaskId)
                            .header("Authorization", "Bearer " + otherUserToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Admin should update any task")
        void adminShouldUpdateAnyTask() throws Exception {
            createTaskAsAuthor();
            var request = new UpdateTaskRequest("Admin Updated", null, null, null, null, null);
            mockMvc.perform(put("/api/v1/tasks/" + createdTaskId)
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.title").value("Admin Updated"));
        }

        @Test
        @DisplayName("Should reject blank title on update")
        void shouldRejectBlankTitleOnUpdate() throws Exception {
            createTaskAsAuthor();
            var request = new UpdateTaskRequest("   ", null, null, null, null, null);
            mockMvc.perform(put("/api/v1/tasks/" + createdTaskId)
                            .header("Authorization", "Bearer " + authorToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Author should unassign via PUT with unassign=true")
        void authorShouldUnassignViaPut() throws Exception {
            var createRequest = new CreateTaskRequest("Task to unassign via PUT", null, null, null, otherUserId);
            var createResult = mockMvc.perform(post("/api/v1/tasks")
                            .header("Authorization", "Bearer " + authorToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(createRequest)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.assignee").exists())
                    .andReturn();
            var taskId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

            var updateRequest = new UpdateTaskRequest(null, null, null, null, null, true);
            mockMvc.perform(put("/api/v1/tasks/" + taskId)
                            .header("Authorization", "Bearer " + authorToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(updateRequest)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.assignee").value(org.hamcrest.Matchers.nullValue()));
        }
    }

    @Nested
    @DisplayName("Delete Task")
    class DeleteTaskTests {

        @Test
        @DisplayName("Author should delete their task")
        void authorShouldDeleteTask() throws Exception {
            createTaskAsAuthor();
            mockMvc.perform(delete("/api/v1/tasks/" + createdTaskId)
                            .header("Authorization", "Bearer " + authorToken))
                    .andExpect(status().isNoContent());
            mockMvc.perform(get("/api/v1/tasks/" + createdTaskId)
                            .header("Authorization", "Bearer " + authorToken))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("Non-author should be denied delete")
        void nonAuthorShouldBeDeniedDelete() throws Exception {
            createTaskAsAuthor();
            mockMvc.perform(delete("/api/v1/tasks/" + createdTaskId)
                            .header("Authorization", "Bearer " + otherUserToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Admin should delete any task")
        void adminShouldDeleteAnyTask() throws Exception {
            createTaskAsAuthor();
            mockMvc.perform(delete("/api/v1/tasks/" + createdTaskId)
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isNoContent());
        }
    }

    @Nested
    @DisplayName("Get Tasks (paginated)")
    class GetTasksTests {

        @Test
        @DisplayName("Should return paginated tasks")
        void shouldReturnPaginatedTasks() throws Exception {
            createTaskAsAuthor();
            mockMvc.perform(get("/api/v1/tasks")
                            .header("Authorization", "Bearer " + authorToken)
                            .param("page", "0")
                            .param("size", "10"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content").isArray())
                    .andExpect(jsonPath("$.page").exists())
                    .andExpect(jsonPath("$.totalElements").exists())
                    .andExpect(jsonPath("$.totalPages").exists());
        }

        @Test
        @DisplayName("Should filter by status")
        void shouldFilterByStatus() throws Exception {
            createTaskAsAuthor();
            mockMvc.perform(get("/api/v1/tasks")
                            .header("Authorization", "Bearer " + authorToken)
                            .param("status", "TODO"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[0].status").value("TODO"));
        }

        @Test
        @DisplayName("Should filter by assigneeId")
        void shouldFilterByAssigneeId() throws Exception {
            var request = new CreateTaskRequest("Task for filter", null, null, null, otherUserId);
            mockMvc.perform(post("/api/v1/tasks")
                            .header("Authorization", "Bearer " + authorToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isCreated());

            mockMvc.perform(get("/api/v1/tasks")
                            .header("Authorization", "Bearer " + authorToken)
                            .param("assigneeId", String.valueOf(otherUserId)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content").isArray())
                    .andExpect(jsonPath("$.content[0].assignee.id").value(otherUserId));
        }
    }

}
