# URL Shortener - PostgreSQL, Redis, Nginx, and Docker Interview Guide

This guide contains likely interview questions about the project and suggested answer points.

## 1. Project Questions

### Q1. What does this project do?

A URL-shortening service:

- Converts a long URL into a seven-character code.
- Saves the mapping.
- Redirects visitors to the original URL.
- Tracks deduplicated clicks.
- Provides an administrator dashboard.

### Q2. How does the application create a short URL?

The request reaches `POST /api/urls`. The service validates the URL, searches for an existing mapping, generates a random Base62 code, saves it in PostgreSQL, and caches it in Redis.

### Q3. How is a duplicate short code handled?

The database has a unique constraint on `short_code`. If saving produces a data integrity violation, the service retries code generation up to five times.

### Q4. What happens when the same original URL is submitted again?

The repository searches for the first existing `originalUrl`. If found, the existing mapping is returned and cached again.

### Q5. What status is used for redirects?

HTTP 302 Found is used. The original URL is placed in the `Location` response header.

### Q6. How is click counting implemented?

The code increments a database click count. Redis prevents the same IP and short code from incrementing the count repeatedly within sixty seconds.

### Q7. What is the limitation of IP-based click deduplication?

Users behind shared IP addresses or corporate networks may be combined. A production system might use authenticated-user identifiers, first-party cookies, or privacy-conscious analytics.

## 2. Java and Spring Boot Questions

### Q8. What is Spring Boot?

Spring Boot is a Java framework that simplifies Spring application setup with embedded servers, dependency management, and common configuration conventions.

### Q9. Why use a service layer?

It separates business rules from HTTP handling and database operations. The controller receives requests, while the service handles URL validation, caching, code generation, and clicks.

### Q10. What does `@RestController` do?

It combines `@Controller` and `@ResponseBody`, allowing methods to return JSON or HTTP responses.

### Q11. What does `@Transactional` do?

It manages a database transaction boundary. If required operations fail, transaction behavior can roll back according to Spring's rules.

### Q12. Why does the repository extend `JpaRepository`?

Spring Data JPA provides standard CRUD operations. Custom lookup and update methods can be declared by method name or JPQL.

### Q13. What is a JPA entity?

A JPA entity represents a database table row. `UrlMapping` maps to `url_mappings`.

### Q14. What is Lombok used for in this project?

The Maven configuration includes Lombok, although the current `UrlMapping` class provides getters and setters explicitly.

### Q15. How are invalid URLs handled?

The DTO uses Bean Validation annotations. The service performs additional host, DNS, localhost, and private-address checks.

### Q16. What is `LocalDateTime` used for?

It stores the link creation date and time in the application. PostgreSQL stores the JPA-mapped timestamp.

## 3. PostgreSQL Questions

### Q17. What does PostgreSQL store?

The permanent list of short codes, original URLs, click counts, and creation timestamps.

### Q18. Why is `short_code` unique?

Every short code must identify only one destination. A unique constraint prevents two mappings from using the same code.

### Q19. What is JPA's `ddl-auto=update` setting?

Hibernate attempts to update the database schema based on entity definitions. It is convenient for development but is not recommended as the only migration strategy for production.

### Q20. What is an atomic database update?

The repository executes an SQL-style JPA update that changes the click count directly in the database:

```text
click_count = click_count + 1
```

This is safer than reading and separately writing the same value.

### Q21. How would you improve the PostgreSQL schema?

- Add a unique index on `short_code`.
- Index `original_url` if duplicate searches are frequent.
- Index `created_at` for sorting.
- Add migration scripts.
- Add database constraints.
- Add optional expiration and owner fields.

### Q22. How would you scale database reads?

Use Redis caching, PostgreSQL read replicas, connection pooling, and appropriate indexes. Writes can use partitioning or sharding for very large volumes.

### Q23. How does PostgreSQL connect to the application in Docker?

The application uses `urlshortener-db:5432` from Docker's internal network. On the host, the existing local configuration uses port 5433.

### Q24. What happens if PostgreSQL is unavailable?

The application cannot create or retrieve permanent mappings. Caching may serve known mappings only until the cache is cleared. A production deployment needs health checks and database recovery procedures.

## 4. Redis Questions

### Q25. Why is Redis used?

Redis provides fast temporary storage for URL mappings and security counters.

### Q26. What is cached?

The original URL is cached with the key `url:<shortCode>` for 24 hours.

### Q27. What happens if Redis is unavailable?

The service catches Redis exceptions and reads or updates PostgreSQL instead.

### Q28. Why are Redis keys given time-to-live values?

TTL prevents stale or temporary keys from remaining forever and controls memory usage.

### Q29. What Redis operation is used for click deduplication?

`SET key value NX EX 60`, represented here by `setIfAbsent(..., Duration.ofSeconds(60))`. It succeeds only once within the sixty-second window.

### Q30. How are login failures tracked?

Redis increments `login_fail:<ip>`. The first failure starts a fifteen-minute expiration. Five failures block login attempts from that IP.

### Q31. Is Redis the source of truth?

No. PostgreSQL is the permanent source of truth. Redis is a cache and temporary security store.

### Q32. What is Redis cache eviction?

When a URL is deleted, the application deletes `url:<shortCode>` from Redis so the deleted link cannot remain cached.

### Q33. How would Redis data loss affect this project?

Existing database mappings remain safe. Cached mappings may be loaded again from PostgreSQL. Login counters and recent click deduplication may be reset.

## 5. Nginx Questions

### Q34. What is Nginx used for here?

Nginx is the public reverse proxy. It forwards requests to Spring Boot and applies rate limits, connection limits, and security headers.

### Q35. What is a reverse proxy?

A reverse proxy accepts external requests and forwards them to backend services, hiding the backend address and centralizing security.

### Q36. What is `proxy_pass`?

It sends a matching HTTP request to the configured backend, in this project `http://spring_backend`.

### Q37. How does Nginx identify the real client IP?

It reads forwarded headers and supports local/Docker network forwarding. Spring also reads `X-Forwarded-For`.

### Q38. What is the purpose of rate limiting?

It reduces URL spam, brute-force login attempts, scraping, and click abuse.

### Q39. Explain the current limits.

- Login: one request per second.
- URL creation: five requests per minute.
- Redirect: ten requests per second.
- Maximum simultaneous connections: fifteen per IP.
- Maximum request body: 16 KB.

### Q40. What happens when a limit is exceeded?

Nginx returns HTTP 429 Too Many Requests.

### Q41. What security headers are enabled?

- Frame embedding prevention.
- MIME sniffing prevention.
- Referrer policy.
- Content Security Policy.
- Nginx version hiding.

### Q42. What is missing for HTTPS?

The Compose file publishes port 443 but the Nginx file is currently configured for port 80 only. Real TLS certificates and TLS listener configuration are required.

## 6. Docker and Docker Compose Questions

### Q43. Why use Docker?

Docker packages services and dependencies into repeatable containers, reducing differences between development and deployment environments.

### Q44. What is Docker Compose?

Docker Compose defines and starts a group of related containers with one configuration file.

### Q45. What services are started by this project?

PostgreSQL, Redis, the Spring Boot application, and Nginx.

### Q46. Why use Docker volumes?

Volumes persist PostgreSQL and Redis data when containers are recreated.

### Q47. What are named volumes used for?

- `postgres_data` stores PostgreSQL database files.
- `redis_data` stores Redis append-only data.

### Q48. What is `depends_on`?

It controls container startup order. Here, the application waits for database and Redis health checks.

### Q49. What is a health check?

A Docker check that verifies a service is ready. PostgreSQL uses `pg_isready`, and Redis uses `redis-cli ping`.

### Q50. How does Docker service discovery work in this project?

Containers communicate using Compose service names:

- `urlshortener-db`
- `urlshortener-redis`
- `urlshortener-app`

Docker's internal DNS resolves these names.

### Q51. What is the Dockerfile build process?

First, Maven compiles the application in a JDK image. Next, the JAR is copied into a smaller JRE runtime image.

### Q52. Why use a multi-stage Docker build?

The final image excludes build tools and source dependencies, making the image smaller and reducing its attack surface.

### Q53. What does `restart: unless-stopped` do?

Docker restarts the container automatically unless it was manually stopped.

### Q54. How would you deploy this project to the cloud?

Options include:

- Azure Container Apps or Azure App Service.
- Managed PostgreSQL and Redis services.
- Containerized Nginx or Azure Application Gateway.
- A container registry.
- Secrets and environment variables stored through managed secrets.

## 7. Security Questions

### Q55. How are passwords protected?

Spring Security uses a BCrypt password encoder.

### Q56. How is the public URL from SSRF validated?

The service:

- Requires an HTTP or HTTPS URI.
- Rejects missing hosts.
- Rejects localhost.
- Resolves the host.
- Rejects loopback, link-local, site-local, and any-network addresses.

### Q57. What is SSRF?

Server-Side Request Forgery occurs when an attacker makes a server interact with an internal or protected network endpoint.

### Q58. What login control is implemented?

After five failed login attempts, Redis blocks further login requests from the same IP for fifteen minutes.

### Q59. What credentials should be removed from the source?

Database passwords and administrator usernames/passwords. Use environment variables or a secret manager.

### Q60. How should HTTPS be implemented?

Configure Nginx TLS listeners, provide a valid certificate and private key, redirect HTTP to HTTPS, and keep private keys outside source control.

## 8. Architecture and Scaling Questions

### Q61. Why did you choose PostgreSQL?

It provides reliable structured storage, unique constraints, transactions, and SQL indexing.

### Q62. Why did you choose Redis?

It offers low-latency key-value storage and atomic operations with expiration support.

### Q63. Which component is the source of truth?

PostgreSQL. Redis is cache and temporary state.

### Q64. How would you scale the Spring Boot application?

Run multiple replicas behind Nginx or a load balancer. Add Redis/PostgreSQL pooling and externalize security/session state.

### Q65. How would you handle millions of links?

- Use a better distributed short-code strategy.
- Add database indexes.
- Partition or shard large tables.
- Add caching and read replicas.
- Use asynchronous analytics.
- Add monitoring and capacity tests.

### Q66. How would you ensure the short code is unique in a distributed system?

Options include database unique constraints with retry, random-code generation, a central ID generator, or a distributed key-generation service.

### Q67. What are tradeoffs in random seven-character codes?

Advantages:

- No predictable sequence.
- Simple implementation.

Disadvantages:

- Collision probability requires retry logic.
- Database storage grows as the keyspace becomes full.

### Q68. What improvements would you make first?

1. Move secrets out of source configuration.
2. Add HTTPS.
3. Add database migrations.
4. Add comprehensive tests.
5. Add audit and metrics logs.
6. Replace in-memory administrator accounts with persistent identities.

## 9. System Design Whiteboard Questions

### Q69. Design this system for 100 million short links.

Mention:

- Stateless application replicas.
- PostgreSQL sharding or partitioning.
- Redis cache.
- Distributed unique-code generation.
- Load balancing.
- CDN or edge redirects.
- Async click analytics.
- Monitoring and alerting.
- Backup and disaster recovery.

### Q70. What should be measured in production?

- Requests per second.
- Redirect latency.
- Cache hit ratio.
- PostgreSQL query latency.
- Redis memory and evictions.
- Login failures.
- Rate-limit responses.
- Application error rates.
- Container CPU and memory.

### Q71. How would you back up the system?

Create scheduled PostgreSQL backups and test restoration. Export or persist Redis only when required because Redis is not the permanent source of truth.

### Q72. How would you perform a zero-database-downtime deployment?

Use backward-compatible schema migrations, deploy application replicas, keep old and new schema versions compatible during rollout, and monitor before removing old fields.
