package com.taskmanager.config;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

@Component
public class TaskMetrics {

    private static final String METRIC_PREFIX = "taskmanager.tasks.";
    private final Counter tasksCreated;
    private final Counter tasksUpdated;
    private final Counter tasksDeleted;

    public TaskMetrics(MeterRegistry registry) {
        this.tasksCreated = registry.counter(METRIC_PREFIX + "created", "operation", "create");
        this.tasksUpdated = registry.counter(METRIC_PREFIX + "updated", "operation", "update");
        this.tasksDeleted = registry.counter(METRIC_PREFIX + "deleted", "operation", "delete");
    }

    public void incrementCreated() {
        tasksCreated.increment();
    }

    public void incrementUpdated() {
        tasksUpdated.increment();
    }

    public void incrementDeleted() {
        tasksDeleted.increment();
    }
}
