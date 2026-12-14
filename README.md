# CloudNest ☁️

**A personal cloud storage and secure file-sharing platform** built with React, Java 17, Spring Boot, PostgreSQL, Flyway, JWT authentication, and Amazon S3.

[![Live application](https://img.shields.io/badge/Live-CloudNest-2563eb)](https://cloud-nest-frontend.vercel.app/)
[![Java](https://img.shields.io/badge/Java-17-orange)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-6DB33F)](https://spring.io/projects/spring-boot)
[![PostgreSQL](https://img.shields.io/badge/Database-PostgreSQL-4169E1)](https://www.postgresql.org/)

## Live application

- **Frontend:** https://cloud-nest-frontend.vercel.app/
- **Repository:** https://github.com/developer4949-code/CloudNest49

![CloudNest application preview](./cloudnest-full-preview.png)

## Overview

CloudNest lets users upload, organize, version, download, and securely share files. The backend exposes REST APIs, authenticates requests with JWTs, enforces document ownership and reviewer permissions, stores file metadata in PostgreSQL, and stores file objects in Amazon S3.

## Key features

- **Authentication:** signup/login flow, BCrypt password hashing, stateless JWT authentication.
- **File management:** authenticated uploads and downloads, metadata persistence, and version history.
- **Sharing and authorization:** owner-controlled access grants, reviewer access, revocation, and expiry checks.
- **Storage:** PostgreSQL metadata with S3 object storage and pre-signed download/preview URLs.
- **Database migrations:** versioned schema migrations managed by Flyway.
- **Dashboard APIs:** owned/shared document views, storage summary, and sharing activity.

## Architecture

### High-level architecture

```mermaid
flowchart TD
    U[User / Browser] --> FE[React + Vite Frontend]
    FE -->|HTTPS / REST| API[Spring Boot REST API]
    API --> SEC[Spring Security + JWT]
    API --> DB[(PostgreSQL)]
    API --> S3[(Amazon S3)]
    API --> MIG[Flyway Migrations]
    MIG --> DB
```

### Backend request flow

```mermaid
flowchart LR
    C[Controller] --> S[Service Layer]
    S --> R[Spring Data JPA Repository]
    R --> DB[(PostgreSQL)]
    S --> OBJ[ S3 Service ]
    OBJ --> S3[(Amazon S3)]
```

The backend follows a layered structure: controllers handle HTTP requests, services implement business rules, repositories access relational data, and the S3 service encapsulates object-storage operations.

## Technology stack

| Area | Technologies |
|---|---|
| Backend | Java 17, Spring Boot 3.3.5 |
| API | Spring Web, REST, multipart file upload |
| Security | Spring Security, JWT, BCrypt |
| Persistence | Spring Data JPA, Hibernate, PostgreSQL |
| Schema management | Flyway |
| Object storage | AWS SDK for Java 2.x, Amazon S3 |
| Frontend | React, Vite, React Router, Axios |
| Testing | JUnit 5, Mockito, Spring Boot Test |
| Build | Maven, npm |

## Repository structure

```text
CloudNest49/
├── cloud-nest-backend/
│   └── CloudNest_Backend-main/
│       ├── src/main/java/com/example/cloudnestbackend/
│       │   ├── config/
│       │   ├── controller/
│       │   ├── dto/
│       │   ├── entity/
│       │   ├── exception/
│       │   ├── repository/
│       │   ├── security/
│       │   ├── service/
│       │   └── util/
│       ├── src/main/resources/
│       │   ├── application.properties
│       │   └── db/migration/
│       ├── src/test/java/com/example/cloudnestbackend/
│       └── pom.xml
└── CloudNest-frontend/
    └── CloudNest-frontend-main/
```

## Getting started

### Prerequisites

- JDK 17 or later
- Maven (or use the included Maven wrapper)
- Node.js and npm for the frontend
- PostgreSQL database
- AWS S3 bucket and AWS credentials/role with the required bucket permissions

### 1. Clone the repository

```bash
git clone https://github.com/developer4949-code/CloudNest49.git
cd CloudNest49
```

### 2. Configure the backend

Open a terminal in the backend project:

```bash
cd cloud-nest-backend/CloudNest_Backend-main
```

Set the environment variables expected by `src/main/resources/application.properties`:

| Variable | Purpose |
|---|---|
| `JWT_SECRET` | Secret used to sign JWTs |
| `SPRING_DATASOURCE_URL` | PostgreSQL JDBC URL, e.g. `jdbc:postgresql://localhost:5432/cloudnest` |
| `SPRING_DATASOURCE_USERNAME` | PostgreSQL username |
| `SPRING_DATASOURCE_PASSWORD` | PostgreSQL password |
| `AWS_ACCESS_KEY` | AWS access key, when using static credentials |
| `AWS_SECRET_KEY` | AWS secret key, when using static credentials |
| `AWS_REGION` | AWS region for the S3 bucket |
| `AWS_S3_BUCKET` | S3 bucket name |

For local development, configure these variables in your IDE or shell. Do not commit real credentials or secrets. In an AWS deployment, prefer an IAM role and the AWS SDK's default credential provider chain over long-lived access keys; align the application configuration with that approach before removing the static credential variables.

Run the backend:

```bash
./mvnw spring-boot:run
```

The API runs on port `8080` by default (or the value of `PORT`).

### 3. Run the frontend

From the repository root, open another terminal:

```bash
cd CloudNest-frontend/CloudNest-frontend-main
npm install
npm run dev
```

Configure the frontend API base URL for your local backend using the frontend's existing environment/configuration setup.

## Testing

The backend tests use **JUnit 5 and Mockito**. Service tests mock repository and S3 dependencies, so the unit-test suite does not need a live PostgreSQL database or AWS account.

Run the tests from `cloud-nest-backend/CloudNest_Backend-main`:

```bash
./mvnw test
```

The suite covers:

| Test class | Behaviour covered |
|---|---|
| `DocumentServiceTest` | Successful upload, missing owner, initial version metadata, version upload, owner-only version updates, access grants, owner-only sharing, owner/reviewer download authorization, unauthorized download denial, and owner-only revocation |
| `AuthServiceTest` | Password encoding during signup, duplicate-email rejection, successful authentication, and invalid-password rejection |
| `CloudNestBackendApplicationTests` | Health controller response |

These are unit tests with mocked collaborators; they do not replace integration tests against PostgreSQL, security-filter tests, or tests against a real/test S3-compatible service.

## API areas

The backend exposes API groups for:

- Authentication: `/api/auth`
- Health: `/api/health`
- Documents: `/api/documents`
- Secure review: `/review/**`

See the controller classes under `cloud-nest-backend/CloudNest_Backend-main/src/main/java/com/example/cloudnestbackend/controller` for the implemented routes and request parameters.

## Engineering practices demonstrated

- Object-oriented Java and layered Spring Boot application design
- REST API development and request handling
- Authentication, authorization, and ownership validation
- Relational persistence with PostgreSQL and Spring Data JPA
- Database schema versioning with Flyway
- Cloud object storage integration with Amazon S3
- Unit testing with JUnit 5, Mockito, and isolated test doubles

## Future improvements

- Add PostgreSQL integration tests using Testcontainers.
- Add controller tests for authentication and authorization responses.
- Add contract/API documentation and automated API examples.
- Move all production AWS access to IAM roles and least-privilege policies.
- Add CI to run the Maven test suite on every pull request.

---

**CloudNest** — secure file management with a Java/Spring Boot backend and cloud object storage.
