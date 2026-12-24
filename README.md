# Fugas API — Personal Finance, Micro-Expense & Smart Inbox Backend

API-first backend powering **[Fugas iOS](https://github.com/adritmurillo/fugas-ios)**, a personal finance and micro-expense ("gastos hormiga") platform tailored to Peru (`PEN` / `USD`, variable incomes, Yape/Plin, Peruvian banks, and offline mobile sync).

Built with **Java 21**, **Spring Boot 3.5**, **PostgreSQL 16**, and **Flyway (V1–V4)** under strict **Hexagonal Architecture (Ports & Adapters)** with zero framework imports inside `domain/` and `application/`.

---

## Architecture

```mermaid
flowchart LR
    iOS["Fugas iOS Client<br/>(SwiftUI · SwiftData · AppIntents)"] -->|JWT Bearer · HTTPS/REST| Web["Web Inbound Adapters<br/>(Controllers + OpenAPI 3)"]
    Web --> PortsIn["Inbound Use Case Ports<br/>(Pure Java)"]
    PortsIn --> App["Application Services<br/>(Finance · Sync · Inbox · Rules · Auth)"]
    App --> Domain["Pure Domain Core<br/>(BigDecimal · Money · Classifiers · Parsers)"]
    App --> PortsOut["Outbound Repository Ports"]
    PortsOut --> JPA["PostgreSQL 16 + Flyway V1–V4<br/>(JPA Adapters)"]
    PortsOut --> CSV["Local CSV / In-Memory<br/>(CLI & Test Profile)"]
```

### Core Engineering Highlights
* **Strict Hexagonal Isolation:** `domain/` and `application/` have `0` dependencies on Spring, JPA, Hibernate, or Security. All monetary calculations use `BigDecimal` (`RoundingMode.HALF_UP`) with explicit multi-currency conversion (`PEN` / `USD`).
* **Multi-Tenant Security & Privacy:** Stateless **OAuth2 JWT (HS256)** + `BCrypt`, strict `user_id` isolation across every table (anti-IDOR verified in integration tests), and full **Right to Erasure** (`DELETE /api/v1/auth/account` with `ON DELETE CASCADE`).
* **Variable Income & Discretionary Pace Engine:** Models variable incomes alongside `FIXED`, `REGULAR`, and `MICRO` expenses, computing daily spending pace strictly on discretionary remaining budget.
* **Idempotent Peruvian Ingestion:** SHA-256 idempotent Yape/Bank CSV statement importer (`multipart/form-data`, 2 MB cap) + Peruvian push/email notification parser (Yape, Plin, BCP, Interbank, BBVA) with spam/OTP filtering.
* **Offline-First Delta Sync (Flyway `V3`):** Client-generated UUID upserts (`POST /api/v1/sync/push`) with cross-tenant hijack protection and soft-delete tombstones (`deleted_at`) for delta pulls (`GET /api/v1/sync/pull?since=...`).
* **Smart "Por confirmar" Inbox & Auto-Learned Merchant Rules (Flyway `V4`):** Auto-detected Apple Pay, Shortcut, and bank notification transactions queue in `pending_transactions`, confirm atomically in batches (`POST /api/v1/inbox/confirm-batch`, zero $N+1$), and automatically train per-user `merchant_rules` (`GET/PUT/DELETE /api/v1/rules`).
* **Recurring Subscription Detection & OWASP Excel Export:** Detects recurring charges and exports UTF-8 BOM CSV reports defended against Spreadsheet Formula Injection (`=`, `+`, `-`, `@`).

---

## Tech Stack
* **Runtime & Framework:** Java 21, Spring Boot 3.5, Spring Security (OAuth2 Resource Server JWT), Spring Data JPA, Springdoc OpenAPI 3 (`/swagger-ui.html`)
* **Database & Migrations:** PostgreSQL 16, Flyway (`V1` schema, `V2` multi-tenant users, `V3` offline sync tombstones, `V4` pending inbox & merchant rules)
* **Testing & DevOps:** JUnit 5, Spring MockMvc, Docker Compose, Maven Wrapper (`./mvnw`)

---

## API Overview

| Domain | Endpoints |
| :--- | :--- |
| **Auth & Privacy** | `POST /api/v1/auth/register`, `POST /api/v1/auth/login`, `DELETE /api/v1/auth/account` |
| **Cashflow & Budgets** | `GET/POST/DELETE /api/v1/expenses`, `GET/POST/DELETE /api/v1/incomes`, `GET/PUT /api/v1/budgets/{yearMonth}` |
| **Analytics & Reports** | `GET /api/v1/analytics/summary`, `GET /api/v1/analytics/categories`, `GET /api/v1/analytics/subscriptions`, `GET /api/v1/reports/monthly.csv` |
| **Savings Goals** | `GET/POST /api/v1/goals`, `POST /api/v1/goals/{id}/contribute`, `POST /api/v1/goals/{id}/withdraw`, `DELETE /api/v1/goals/{id}` |
| **Imports & Offline Sync** | `POST /api/v1/imports/csv`, `POST /api/v1/imports/notifications`, `POST /api/v1/sync/push`, `GET /api/v1/sync/pull` |
| **Pending Inbox & Rules** | `GET/POST /api/v1/inbox`, `POST /api/v1/inbox/notifications`, `POST /api/v1/inbox/confirm-batch`, `DELETE /api/v1/inbox/{id}`, `GET/PUT/DELETE /api/v1/rules` |

---

## Quick Start

### 1. Start PostgreSQL 16 (port `5438`)
```bash
docker compose up -d
```

### 2. Run the API (`http://localhost:8080`)
```bash
./mvnw spring-boot:run
```
Interactive Swagger documentation is available at `http://localhost:8080/swagger-ui.html`.

### 3. Run Automated Tests (`38/38` passing)
```bash
# Unit + MockMvc REST integration tests (37 tests, no Docker required)
./mvnw test

# Live PostgreSQL 16 + Flyway V1–V4 integration test (requires Docker container running)
./mvnw -DrunPostgresTests=true -Dtest=PostgresFlywayIntegrationTest test
```
