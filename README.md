# Spring Boot Assignment

Java 17, Spring Boot 4.1.4, Maven.

## Prerequisites

- JDK 17 or newer. Maven is not needed; the project includes the Maven Wrapper.
- PostgreSQL. With Docker:

```bash
docker run -d --name postgres -e POSTGRES_USER=app -e POSTGRES_PASSWORD=change-me -p 127.0.0.1:5432:5432 postgres:18
```

## Setup files

| File | What it does |
|---|---|
| `src/main/resources/application.yml` | Application settings. Reads the environment variables below. |
| `.env.example` | Template for local settings. Copy it to `.env`. |
| `Dockerfile` | Builds the jar with Maven, then runs it on a Java 17 runtime as a non-root user. |
| `.dockerignore` | Keeps `.env`, git data and build output out of the image. |
| `render.yaml` | Defines the Render web service and PostgreSQL database, both on the free plan. |

## Environment variables

| Variable | Purpose | Local (`.env`) | Render |
|---|---|---|---|
| `DB_HOST` | Database host | `localhost` (default) | Filled in from the database |
| `DB_PORT` | Database port | `5432` (default) | Filled in from the database |
| `DB_NAME` | Database name | `postgres` (default) | Filled in from the database |
| `DB_USERNAME` | Database user | Your local user | Filled in from the database |
| `DB_PASSWORD` | Database password | Your local password | Filled in from the database |
| `PORT` | HTTP port | `8080` (default) | Set by Render |

- **Local:** copy `.env.example` to `.env` and set the user and password to match your
  PostgreSQL. The app reads `.env` when it starts from the project folder.
- **Render:** nothing is typed by hand. `render.yaml` links each `DB_*` variable to the
  database. The values are in the Render dashboard, under the web service's Environment tab.

Passwords are never committed. `.env` is ignored by git.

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

Live URL: https://innovaccer-assignment.onrender.com/api/health

Every push to `main` builds the `Dockerfile` on Render and deploys it. The new version
goes live only after `/api/health` responds successfully, which includes a database check.

Free plan limits:

- The app sleeps after 15 minutes without requests. The next request takes about a minute.
- The database expires 30 days after it was created (on 29 January 2027).
- The database accepts connections only from inside Render, not from a local machine.
