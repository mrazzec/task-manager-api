# Changelog

## [1.0.0] - 2026-03-16

### Added
- REST API for task management
- JWT authentication (register, login)
- Task CRUD with permission checks (author/ADMIN)
- Filtering by status, assigneeId, authorId
- Rate limiting (auth: 10/min, API: 100/min)
- Optimistic locking (version)
- TraceId for request tracing
- Production profile (Swagger off, HikariCP, graceful shutdown)
