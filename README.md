# Spring Boot Assignment

Java 17, Spring Boot 4.1.4, Maven.

## Prerequisites

JDK 17 or newer. Maven is not needed; the project includes the Maven Wrapper.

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

Response: `{"status":"UP"}`

## Run the tests

```bash
./mvnw test
```
