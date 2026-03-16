package com.taskmanager.repository;

import com.taskmanager.entity.Task;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

public interface TaskRepositoryExt {

    Page<Task> findAllWithAuthorAndAssignee(Specification<Task> spec, Pageable pageable);
}
