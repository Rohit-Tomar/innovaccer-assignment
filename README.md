# Spring Boot Assignment

Java 17, Spring Boot 4.1.4, Maven.

## Prerequisites

- JDK 17 or newer. Maven is not needed; the project includes the Maven Wrapper.
- PostgreSQL. With Docker:

```bash
docker run -d --name postgres -e POSTGRES_USER=app -e POSTGRES_PASSWORD=change-me -p 127.0.0.1:5432:5432 postgres:18
```

## Configuration

Settings come from environment variables. For local runs, copy `.env.example` to
`.env` and edit it. `.env` is ignored by git.

| Variable | Default | Purpose |
|---|---|---|
| `DB_HOST` | `localhost` | Database host |
| `DB_PORT` | `5432` | Database port |
| `DB_NAME` | `postgres` | Database name |
| `DB_USERNAME` | none | Database user |
| `DB_PASSWORD` | none | Database password |
| `PORT` | `8080` | HTTP port |

## Run

macOS / Linux:

```bash
./mvnw spring-boot:run
```

Windows:

```bat
mvnw.cmd spring-boot:run
```

The application starts at http://localhost:8080

## Check that it is running

```bash
curl http://localhost:8080/api/health
```

Response: `{"status":"UP","database":"UP"}`. If the database cannot be reached, the
response is HTTP 503 with both values set to `DOWN`.

## Run the tests

```bash
./mvnw test
```

The tests do not need a database.

## Run with Docker

```bash
docker build -t assignment .
docker run --rm --env-file .env -e DB_HOST=host.docker.internal -p 8080:8080 assignment
```

## Deployment

`render.yaml` defines a free web service and a free PostgreSQL database on Render.
Every push to `main` deploys automatically to
https://innovaccer-assignment.onrender.com (health check: `/api/health`). On the free plan the app sleeps after
15 minutes without requests, and the next request takes about a minute.
