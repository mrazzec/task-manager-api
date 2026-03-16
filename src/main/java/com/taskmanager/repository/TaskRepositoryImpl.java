package com.taskmanager.repository;

import com.taskmanager.entity.Task;
import jakarta.persistence.EntityGraph;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class TaskRepositoryImpl implements TaskRepositoryExt {

    private final EntityManager entityManager;

    public TaskRepositoryImpl(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public Page<Task> findAllWithAuthorAndAssignee(Specification<Task> spec, Pageable pageable) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Task> query = cb.createQuery(Task.class);
        Root<Task> root = query.from(Task.class);

        if (spec != null) {
            Predicate predicate = spec.toPredicate(root, query, cb);
            if (predicate != null) {
                query.where(predicate);
            }
        }
        query.orderBy(cb.desc(root.get("createdAt")));

        EntityGraph<Task> graph = entityManager.createEntityGraph(Task.class);
        graph.addAttributeNodes("author", "assignee");

        TypedQuery<Task> typedQuery = entityManager.createQuery(query);
        typedQuery.setHint("jakarta.persistence.fetchgraph", graph);
        typedQuery.setFirstResult((int) pageable.getOffset());
        typedQuery.setMaxResults(pageable.getPageSize());

        List<Task> content = typedQuery.getResultList();

        long total = countWithSpec(spec);
        return new PageImpl<>(content, pageable, total);
    }

    private long countWithSpec(Specification<Task> spec) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Long> query = cb.createQuery(Long.class);
        Root<Task> root = query.from(Task.class);
        query.select(cb.count(root));

        if (spec != null) {
            Predicate predicate = spec.toPredicate(root, query, cb);
            if (predicate != null) {
                query.where(predicate);
            }
        }
        return entityManager.createQuery(query).getSingleResult();
    }
}
