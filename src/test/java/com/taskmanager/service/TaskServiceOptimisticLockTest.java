package com.taskmanager.service;

import com.taskmanager.api.model.CreateTaskRequest;
import com.taskmanager.entity.Task;
import com.taskmanager.entity.User;
import com.taskmanager.enums.Role;
import com.taskmanager.enums.TaskPriority;
import com.taskmanager.enums.TaskStatus;
import com.taskmanager.repository.TaskRepository;
import com.taskmanager.repository.UserRepository;
import com.taskmanager.security.CurrentUser;
import org.springframework.security.crypto.password.PasswordEncoder;
import jakarta.persistence.OptimisticLockException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Import(com.taskmanager.TestcontainersConfig.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
@DisplayName("Task Service Optimistic Lock Tests")
class TaskServiceOptimisticLockTest {

    @Autowired
    private TaskService taskService;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private CurrentUser author;
    private Long taskId;

    @BeforeEach
    void setUp() {
        User user = userRepository.findByUsername("author").orElseGet(() -> {
            var u = User.builder()
                    .username("author")
                    .email("author@test.com")
                    .password(passwordEncoder.encode("password1"))
                    .role(Role.USER)
                    .build();
            return userRepository.save(u);
        });
        author = new CurrentUser(user.getId(), user.getUsername(), user.getRole());

        var createRequest = new CreateTaskRequest("Concurrent Update Task", null, null, null, null);
        var response = taskService.createTask(createRequest, author);
        taskId = response.id();
    }

    @Test
    @DisplayName("Should throw OptimisticLockException when concurrent updates conflict")
    void shouldThrowOptimisticLockExceptionOnConcurrentUpdate() throws InterruptedException {
        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        txTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        CountDownLatch bothLoaded = new CountDownLatch(2);
        CountDownLatch proceedToSave = new CountDownLatch(1);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger conflictCount = new AtomicInteger(0);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        for (int i = 0; i < 2; i++) {
            executor.submit(() -> {
                try {
                    txTemplate.execute(status -> {
                        Task task = taskRepository.findWithAuthorAndAssigneeById(taskId).orElseThrow();
                        bothLoaded.countDown();
                        try {
                            proceedToSave.await();
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            throw new RuntimeException(e);
                        }
                        task.setTitle("Updated-" + System.nanoTime());
                        taskRepository.saveAndFlush(task);
                        successCount.incrementAndGet();
                        return null;
                    });
                } catch (Exception e) {
                    Throwable cause = e;
                    while (cause != null) {
                        if (cause instanceof OptimisticLockException) {
                            conflictCount.incrementAndGet();
                            return;
                        }
                        cause = cause.getCause();
                    }
                    throw new RuntimeException(e);
                }
            });
        }

        bothLoaded.await();
        proceedToSave.countDown();
        executor.shutdown();
        executor.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS);

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(conflictCount.get()).isEqualTo(1);
    }
}
