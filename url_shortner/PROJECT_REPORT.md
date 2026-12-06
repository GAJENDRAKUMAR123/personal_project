# URL Shortener - Project Report

**Report date:** December 6, 2026  
**Project type:** Full-stack URL-shortening web application  
**Primary language:** Java  
**Deployment model:** Docker Compose

## 1. Executive Summary

This project provides a working URL-shortening service. It accepts a long public web address, creates a seven-character short code, stores the mapping, and redirects visitors to the original address.

The application uses Spring Boot for the REST API and web interface, PostgreSQL for permanent storage, Redis for caching and security counters, Nginx as a reverse proxy, and Docker Compose for deployment.

The project is suitable as a small application or portfolio demonstration. It includes public link creation, click statistics, an administrator dashboard, URL safety validation, rate limiting, Redis caching, and Docker deployment.

## 2. Business Requirements

The system should:

- Shorten valid public HTTP and HTTPS URLs.
- Return a stable short URL for an already submitted destination.
- Redirect a short code to the original URL.
- Store the number of redirected clicks.
- Allow administrators to list and delete links.
- Prevent localhost and private-network destinations.
- Continue redirecting when Redis is temporarily unavailable.
- Protect login and public endpoints from automated abuse.

## 3. Functional Overview

### 3.1 Short URL Creation

The `POST /api/urls` endpoint receives a JSON body containing `originalUrl`.

The application:

- Rejects blank values.
- Requires an HTTP or HTTPS prefix.
- Resolves the destination host.
- Rejects localhost and private/internal addresses.
- Searches for an existing mapping.
- Generates a secure random seven-character Base62 code.
- Saves a new mapping in PostgreSQL.
- Caches the mapping in Redis for 24 hours.

If code generation produces a duplicate, the service retries up to five times.

### 3.2 Redirect and Click Tracking

The `/{shortCode}` endpoint:

- Accepts exactly seven alphanumeric characters.
- Checks Redis first.
- Falls back to PostgreSQL when Redis has no mapping.
- Extracts the visitor IP from `X-Forwarded-For` or the direct remote address.
- Uses Redis with a sixty-second deduplication window.
- Counts one click for an IP and short code within that window.
- Redirects with HTTP 302 Found.

If Redis is unavailable, redirect and click counting fall back safely to PostgreSQL.

### 3.3 Statistics

The public `GET /api/urls/{shortCode}/stats` endpoint returns the short code, full short URL, original URL, click count, and creation time.

### 3.4 Administrator Management

The administrator page provides:

- Total short-link count.
- Total counted redirects.
- Search by short code or destination URL.
- Link copy actions.
- Link deletion.
- Automatic deletion of the Redis cache entry.

Administrator access requires the configured `ADMIN` role.

## 4. Technical Architecture

```text
+---------------------+
| Web browser         |
+----------+----------+
           |
           v
+---------------------+
| Nginx reverse proxy |
| - rate limiting     |
| - security headers  |
| - IP handling       |
+----------+----------+
           |
           v
+---------------------+
| Spring Boot app     |
| - REST controller   |
| - business service  |
| - JPA repository    |
| - Spring Security   |
+-------+----------+--+
        |          |
        v          v
+-------------+ +-------------+
| PostgreSQL  | | Redis       |
| permanent   | | cache/counters|
+-------------+ +-------------+
```

## 5. Package and Component Responsibilities

| Component | Responsibility |
|---|---|
| `controller` | HTTP routing and request/response handling |
| `service` | URL validation, code generation, caching, redirects, and deletion |
| `repository` | JPA database queries and atomic click increments |
| `model` | PostgreSQL `url_mappings` entity |
| `dto` | Validation and API response records |
| `config` | HTTP authorization and administrator authentication |
| `security` | Login failure counting and temporary blocking |
| `static` | Public and administrator browser interfaces |

## 6. Database Design

Table: `url_mappings`

```text
id          BIGINT, primary key
short_code  VARCHAR(7), unique, required
original_url TEXT, required
click_count BIGINT, required
created_at  TIMESTAMP, required
```

The short code and original URL are indexed indirectly through JPA lookup behavior and application-level database queries. `short_code` is unique to prevent duplicate mappings.

Recommended production indexes:

- Unique index on `short_code`.
- Optional index on `original_url` for duplicate detection.
- Optional index on `created_at` for chronological queries.

## 7. Redis Design

| Redis key pattern | Purpose | TTL |
|---|---|---|
| `url:<shortCode>` | Cached original URL | 24 hours |
| `click:<shortCode>:<ip>` | IP/click deduplication | 60 seconds |
| `login_fail:<ip>` | Failed login count | 15 minutes |

Redis improves read performance and stores temporary security state. PostgreSQL remains the source of truth.

## 8. Security Analysis

### Implemented controls

- Spring Security form login and HTTP Basic authentication.
- BCrypt password encoding.
- Administrator-only URL listing and deletion.
- Public URL creation and redirect access.
- URL syntax validation.
- DNS resolution and private-address validation.
- Five-failed-login blocking for fifteen minutes.
- Nginx request rate limiting.
- Nginx maximum body size of 16 KB.
- Per-IP connection limits.
- Security headers:
  - `X-Frame-Options: DENY`
  - `X-Content-Type-Options: nosniff`
  - `Referrer-Policy`
  - `Content-Security-Policy`
- Scanner/crawler User-Agent blocking.

### Security risks requiring improvement

1. Credentials are in configuration and could remain in source control.
2. An administrator account is stored only in memory.
3. CSRF is disabled, although it is appropriate only with a carefully designed stateless API.
4. IP deduplication can be inaccurate behind network address translation or shared proxies.
5. No HTTPS certificates are included in the current Nginx setup.
6. DNS rebinding and redirect chains could affect URL safety validation.
7. No formal audit log tracks administrator actions.

## 9. Deployment Architecture

Docker Compose starts four services:

1. `urlshortener-db` - PostgreSQL 17.
2. `urlshortener-redis` - Redis 7 with append-only persistence.
3. `urlshortener-app` - Spring Boot JAR on port 8080 internally.
4. `urlshortener-nginx` - public entry point on ports 80 and 443.

Persistent volumes protect PostgreSQL and Redis data across container replacement.

The Docker application image uses a two-stage build:

- Stage 1 uses an Eclipse Temurin JDK and Maven to compile the JAR.
- Stage 2 uses a smaller Eclipse Temurin JRE to run it.

## 10. Quality Assessment

### Strengths

- Clear separation of controller, service, repository, model, and DTO classes.
- Correct use of Spring JPA and Spring Security.
- Redis cache fallback is implemented.
- Docker health checks coordinate startup.
- A secure random generator creates short codes.
- Repeated original URLs reuse existing mappings.
- Nginx adds deployment-level protection.

### Improvements recommended

- Remove secrets from source-controlled configuration.
- Add controller, service, repository, Redis, and security tests.
- Add database migrations with Flyfly or Liquibase.
- Store administrator accounts in PostgreSQL.
- Add distributed rate limiting based on signed proxy configuration.
- Add HTTPS/TLS automation.
- Add structured logging and metrics.
- Add click analytics that distinguish direct repeat clicks from unique users.
- Add short-link expiration and configurable TTL.

## 11. Testing Status

The existing Maven test suite includes:

```java
@SpringBootTest
class DemoApplicationTests {
    @Test
    void contextLoads() {
    }
}
```

This test verifies that the Spring application context loads. It does not currently verify:

- Short URL generation.
- Duplicate URL handling.
- Redirect behavior.
- Click counting.
- Redis cache behavior.
- Administrator authorization.
- Login blocking.
- API validation.
- Database persistence.

## 12. Installation and Verification

### Start

```powershell
docker compose up --build
```

### Verify

```powershell
curl http://localhost
```

Create a short link:

```powershell
curl -X POST http://localhost/api/urls `
  -H "Content-Type: application/json" `
  -d '{\"originalUrl\":\"https://example.com/test\"}'
```

### Stop

```powershell
docker compose down
```

## 13. Project Delivery Checklist

- [ ] Replace all development credentials.
- [ ] Remove secrets from `application.properties`.
- [ ] Configure `.env` locally.
- [ ] Add real HTTPS certificates.
- [ ] Run complete test suites.
- [ ] Test PostgreSQL backup and restore.
- [ ] Test Redis downtime behavior.
- [ ] Test Nginx rate-limit behavior.
- [ ] Document production environment values.
- [ ] Review container logs and health checks.

## 14. Simple Project Explanation

The project is like a machine with several rooms:

- Nginx is the entrance guard.
- Spring Boot is the worker receiving requests.
- PostgreSQL is the permanent notebook.
- Redis is the fast notepad.
- Docker starts and connects every room.
- The browser is the customer who uses the service.

