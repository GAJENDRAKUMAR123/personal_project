# URL Shortener

A complete URL-shortening web application built with Java, Spring Boot, PostgreSQL, Redis, Nginx, and Docker.

Users enter a long URL, receive a seven-character short link, and can view click statistics. An authenticated administrator can search, copy, and delete links.

## Features

- Generate a seven-character short link.
- Reuse an existing link for the same destination URL.
- Redirect short links to their original destinations.
- Track clicks with IP-based deduplication.
- Cache URL mappings in Redis.
- View and search all links in an administrator dashboard.
- Delete links from both PostgreSQL and Redis.
- Protect private-network and localhost destinations.
- Apply login attempt protection and HTTP rate limits.

## Technology Stack

| Area | Technology |
|---|---|
| Backend | Java 17, Spring Boot 4.2 |
| API | Spring Web MVC |
| Database | PostgreSQL 17, Spring Data JPA |
| Cache | Redis 7 |
| Security | Spring Security, BCrypt |
| Frontend | HTML, CSS, JavaScript |
| Reverse proxy | Nginx |
| Build tool | Maven |
| Containerization | Docker and Docker Compose |

## Project Structure

```text
URL-SHORTNER/
|-- Dockerfile
|-- docker-compose.yml
|-- redis.yml
|-- old-docker-compose.yml
`-- demo/demo/
    |-- pom.xml
    |-- nginx.conf
    |-- mvnw
    `-- src/
        |-- main/
        |   |-- java/com/example/demo/
        |   |   |-- controller/    # REST endpoints
        |   |   |-- service/       # Shortening and redirect logic
        |   |   |-- repository/    # Database operations
        |   |   |-- model/         # URL mapping entity
        |   |   |-- dto/           # API request and response records
        |   |   |-- config/        # Spring Security configuration
        |   |   `-- security/      # Login protection
        |   `-- resources/
        |       |-- application.properties
        |       |-- static/        # Public and administrator UI
        |       `-- templates/     # Error template
        `-- test/java/com/example/demo/
            `-- DemoApplicationTests.java
```

## How It Works

```text
Browser
  -> Nginx
  -> Spring Boot controller
  -> URL shortener service
  -> PostgreSQL and Redis
```

When a user creates a link:

1. The browser sends the original URL to `POST /api/urls`.
2. Spring validates that the URL starts with `http://` or `https://`.
3. The service blocks localhost and private-network destinations.
4. The service searches PostgreSQL for an existing mapping.
5. For a new URL, the service generates a random seven-character Base62 code.
6. PostgreSQL stores the mapping.
7. Redis stores a temporary copy for quick future redirects.
8. The browser displays the generated short URL.

When a short link is opened:

1. Nginx applies redirect rate limits.
2. Spring receives the seven-character code.
3. Redis is checked before PostgreSQL.
4. Redis or PostgreSQL returns the original URL.
5. The application updates the click count once for a repeated IP within the configured window.
6. The browser is redirected to the original URL.

## Database Schema

Table: `url_mappings`

| Column | Type | Description |
|---|---|---|
| `id` | BIGINT | Primary key |
| `short_code` | VARCHAR(7) | Unique short code |
| `original_url` | TEXT | Destination URL |
| `click_count` | BIGINT | Number of counted clicks |
| `created_at` | TIMESTAMP | URL creation time |

Spring JPA automatically updates the schema according to `spring.jpa.hibernate.ddl-auto=update`.

## REST API

| Method | Endpoint | Access | Purpose |
|---|---|---|---|
| `POST` | `/api/urls` | Public | Create or reuse a short URL |
| `GET` | `/{shortCode}` | Public | Redirect to the original URL |
| `GET` | `/api/urls/{shortCode}/stats` | Public | Read URL statistics |
| `GET` | `/api/urls` | Administrator | List all URLs |
| `DELETE` | `/api/urls/{shortCode}` | Administrator | Delete a URL |

### Create URL Example

Request:

```http
POST /api/urls
Content-Type: application/json

{
  "originalUrl": "https://example.com/a/very/long/path"
}
```

Example response:

```json
{
  "shortCode": "Ab12Cd3",
  "shortUrl": "http://localhost/Ab12Cd3",
  "originalUrl": "https://example.com/a/very/long/path",
  "clickCount": 0,
  "createdAt": "2026-12-06T14:21:56"
}
```

## Environment Configuration

Create a `.env` file in the project root:

```dotenv
DB_PASSWORD=replace-with-a-secure-database-password
ADMIN_USERNAME=replace-with-an-admin-email
ADMIN_PASSWORD=replace-with-a-secure-admin-password
```

Do not commit real passwords or secrets. Rotate existing credentials if they have already been committed.

## Run with Docker

Requirements:

- Docker Desktop or Docker Engine
- Docker Compose

Start the application:

```powershell
docker compose up --build
```

Open:

- Shortener: `http://localhost`
- Administrator page: `http://localhost/admin.html`

Stop:

```powershell
docker compose down
```

Remove application data as well:

```powershell
docker compose down -v
```

## Run Locally Without Docker

1. Install Java 17 and Maven.
2. Start PostgreSQL and Redis.
3. Configure `src/main/resources/application.properties`.
4. Run:

```powershell
cd demo/demo
.\mvnw.cmd spring-boot:run
```

Open `http://localhost:8080`.

## Docker Services

| Service | Image | Purpose |
|---|---|---|
| `urlshortener-db` | `postgres:17` | Permanent URL storage |
| `urlshortener-redis` | `redis:7-alpine` | Cache and security counters |
| `urlshortener-app` | Local Docker build | Spring Boot API and UI |
| `urlshortener-nginx` | `nginx:1.30.5-alpine` | Reverse proxy and rate limiting |

Persistent Docker volumes:

- `postgres_data`
- `redis_data`

## Security Notes

- Public URL creation is rate limited.
- Short-link redirects are rate limited.
- Login and administrator access are rate limited.
- A maximum of five login failures blocks an IP for fifteen minutes in Redis.
- The application blocks localhost and private, loopback, link-local, and site-local destinations.
- Redis failures fall back to PostgreSQL for redirects and click counting.
- CSRF is disabled because the REST API is stateless.
- Add HTTPS certificates and configure a real hostname before production deployment.

## Testing

Run Maven tests:

```powershell
cd demo/demo
.\mvnw.cmd test
```

The current test suite includes a Spring context-loading test.

## Current Limitations

- Click deduplication is based on IP address, so users behind a shared IP may be combined.
- Admin credentials are loaded into memory rather than a database.
- The current Docker configuration exposes HTTP only.
- Redis and PostgreSQL health is checked by Docker Compose.
- The test suite does not currently cover service, controller, Redis, or security behavior comprehensively.

## Main Source Files

- [Spring Boot entry point](demo/demo/src/main/java/com/example/demo/DemoApplication.java)
- [REST controller](demo/demo/src/main/java/com/example/demo/controller/UrlShortenerController.java)
- [Business service](demo/demo/src/main/java/com/example/demo/service/UrlShortenerService.java)
- [PostgreSQL repository](demo/demo/src/main/java/com/example/demo/repository/UrlMappingRepository.java)
- [Security configuration](demo/demo/src/main/java/com/example/demo/config/SecurityConfig.java)
- [Docker Compose](docker-compose.yml)
- [Nginx configuration](demo/demo/nginx.conf)
