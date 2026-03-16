# Task Manager API

RESTful service for task management on Spring Boot with JWT authentication.

---

## Getting Started (Local Run After Clone)

### Prerequisites

Install the following before running the project:

| Tool | Version | Purpose |
|------|---------|---------|
| **Java** | 17+ | Runtime |
| **Maven** | 3.8+ | Build tool |
| **Docker** | 20+ | PostgreSQL + app (optional, for Docker Compose) |

For local run **without Docker**, you also need:

| Tool | Version | Purpose |
|------|---------|---------|
| **PostgreSQL** | 14+ | Database (localhost:5432) |

### Quick Start (Docker Compose — recommended)

1. Clone the repository:
   ```bash
   git clone <repository-url>
   cd task-manager-api
   ```

2. Create `.env` from example and set JWT secret:
   ```bash
   cp .env.example .env
   ```
   Edit `.env` and set `JWT_SECRET` (minimum 32 characters).

3. Run:
   ```bash
   docker compose up --build
   ```

4. Service is available at http://localhost:8080
   - Swagger UI: http://localhost:8080/swagger-ui.html
   - Health: http://localhost:8080/actuator/health

### Quick Start (Without Docker)

1. Clone the repository:
   ```bash
   git clone <repository-url>
   cd task-manager-api
   ```

2. Ensure PostgreSQL is running on localhost:5432 with database `taskmanager` created.

3. Run with dev profile (fallback JWT secret for local development):
   ```bash
   mvn spring-boot:run -Dspring-boot.run.profiles=dev
   ```

4. Or set JWT_SECRET manually:
   ```bash
   export JWT_SECRET=dev-secret-key-min-32-bytes-for-hs256
   mvn spring-boot:run
   ```

---

## Example requests

**Register:**
```bash
curl -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"user1","email":"user1@test.com","password":"password123"}'
```

**Login:**
```bash
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"user1","password":"password123"}'
```

Response contains `token` — use it in the `Authorization: Bearer <token>` header.

---

## Production

1. Profile `prod`: Swagger disabled, health details hidden, HikariCP configured
2. Required variables: `JWT_SECRET` (≥32 characters)
3. CORS: set `CORS_ALLOWED_ORIGINS` (comma-separated, e.g. `https://app.example.com`). When empty, CORS is not configured — browser requests from other origins will be blocked. Required for SPA/frontend on a different domain.
4. Health check: `GET /actuator/health` (checks DB)
5. Graceful shutdown: 30 sec to complete requests

```bash
export SPRING_PROFILES_ACTIVE=prod
export JWT_SECRET=<secure-secret-min-32-chars>
export CORS_ALLOWED_ORIGINS=https://your-frontend.com
export RATE_LIMIT_TRUSTED_PROXY_IPS=10.0.0.1  # Comma-separated IP(s) of load balancer
docker compose up
```

---

## Environment variables

| Variable | Description | Default |
|----------|-------------|---------|
| JWT_SECRET | JWT secret (required in production) | — |
| JWT_EXPIRATION_MS | Token lifetime (ms) | 86400000 (24h) |
| DB_USERNAME | PostgreSQL user | postgres |
| DB_PASSWORD | PostgreSQL password | postgres |
| CORS_ALLOWED_ORIGINS | Allowed CORS origins (comma-separated) | — |
| RATE_LIMIT_TRUSTED_PROXY_IPS | Comma-separated proxy IPs to trust for X-Forwarded-For | — |

---

## Tests

```bash
mvn test
```

Integration tests use Testcontainers (PostgreSQL).

---

## Stack

- Java 17, Spring Boot 3.2
- Spring Security + JWT (jjwt)
- Spring Data JPA, Flyway
- PostgreSQL
- MapStruct, Bucket4j (rate limiting)
