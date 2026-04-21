# Smart Queue Management System

A production-quality REST API that lets service providers (clinics, banks, shops)
create virtual queues and customers join remotely — eliminating physical waiting lines.

Built as a portfolio project demonstrating real-world Spring Boot architecture.

---

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Java 17 |
| Framework | Spring Boot 3.2.5 |
| Security | Spring Security 6 + JWT (JJWT 0.12.5) |
| Persistence | Spring Data JPA + Hibernate + MySQL 8 |
| Caching | Redis 7 + Spring Cache abstraction |
| Real-time | Server-Sent Events (SseEmitter) |
| Scheduling | Spring @Scheduled |
| Build | Maven |
| Containerisation | Docker + Docker Compose |
| Utilities | Lombok |

---

## Architecture

Controller → Service → Repository

- **DTOs** for every request and response — entities never leave the service layer
- **Custom exceptions** mapped to HTTP status codes via `@RestControllerAdvice`
- **Standard API wrapper** — every response is `{ success, message, data }`
- **Role-based access** — `ROLE_PROVIDER` and `ROLE_CUSTOMER` enforced at method level
- **Redis caching** — waiting counts (TTL 60s) and service times (TTL 5min)
- **SSE registry** — in-memory `ConcurrentHashMap` of live customer connections

---

## Prerequisites

| Tool | Version | Install |
|---|---|---|
| Docker Desktop | 4.x+ | https://docs.docker.com/get-docker/ |
| Docker Compose | v2+ | Included with Docker Desktop |
| Postman | Any | https://www.postman.com/downloads/ |
| Java 17 | 17+ | Only needed for local dev without Docker |
| Maven | 3.9+ | Only needed for local dev without Docker |

---

## Quick Start (Docker — recommended)

### 1. Clone the repository

```bash
git clone https://github.com/yourusername/smart-queue-management.git
cd smart-queue-management
```

### 2. Create the environment file

```bash
cp .env.example .env
```

Edit `.env` if you want to change passwords (defaults work out of the box):

```dotenv
MYSQL_ROOT_PASSWORD=root
MYSQL_DATABASE=queuedb
MYSQL_USER=queueuser
MYSQL_PASSWORD=queuepass
JWT_SECRET=404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970
JWT_EXPIRATION_MS=86400000
```

### 3. Build and start all services

```bash
docker-compose up --build
```

First build takes 3–5 minutes (Maven downloads dependencies).
Subsequent builds take ~30 seconds (dependency layer is cached).

### 4. Verify everything is running

```bash
docker-compose ps
```

Expected output:
NAME                STATUS
smart-queue-app     Up (healthy)
queuedb-mysql       Up (healthy)
queuedb-redis       Up (healthy)

### 5. Confirm the API is live

```bash
curl http://localhost:8080/api/health
```

Expected:
```json
{ "success": true, "message": "Service is running", "data": { "status": "UP" } }
```

---

## Local Development (without Docker)

### Prerequisites
- Java 17 installed
- Maven 3.9+ installed
- MySQL 8 running locally on port 3306
- Redis 7 running locally on port 6379

Start MySQL and Redis via Docker (without the app):

```bash
docker run -d --name mysql \
  -e MYSQL_ROOT_PASSWORD=root \
  -e MYSQL_DATABASE=queuedb \
  -p 3306:3306 mysql:8.0

docker run -d --name redis \
  -p 6379:6379 redis:7-alpine
```

Run the app:

```bash
mvn spring-boot:run
```

---

## API Reference

### Base URL
http://localhost:8080

### Authentication
All endpoints except `/api/auth/**` and `/api/health` require:
Authorization: Bearer <jwt-token>

### Standard Response Format
```json
{
  "success": true,
  "message": "Human-readable result",
  "data": { }
}
```

---

### Auth Endpoints (public)

#### Register
POST /api/auth/register
```json
{
  "name": "Dr. Sharma",
  "email": "sharma@clinic.com",
  "password": "password123",
  "role": "PROVIDER"
}
```
Role must be `PROVIDER` or `CUSTOMER`.

Response `201`:
```json
{
  "success": true,
  "message": "Registration successful",
  "data": {
    "token": "eyJhbGci...",
    "role": "PROVIDER",
    "userId": 1
  }
}
```

#### Login
POST /api/auth/login
```json
{
  "email": "sharma@clinic.com",
  "password": "password123"
}
```

Response `200`:
```json
{
  "success": true,
  "message": "Login successful",
  "data": {
    "token": "eyJhbGci...",
    "role": "PROVIDER",
    "userId": 1
  }
}
```

---

### Provider Endpoints (`ROLE_PROVIDER` only)

#### Create queue
POST /api/queues
Authorization: Bearer <providerToken>
```json
{
  "name": "General Consultation",
  "description": "Walk-in consultations",
  "avgServiceTimeMinutes": 8
}
```

#### List my queues
GET /api/queues/my
Authorization: Bearer <providerToken>

#### Update queue settings
PATCH /api/queues/{queueId}/settings
Authorization: Bearer <providerToken>
```json
{
  "name": "Updated Name",
  "avgServiceTimeMinutes": 10
}
```

#### Update queue status
PUT /api/queues/{queueId}/status
Authorization: Bearer <providerToken>
```json
{ "status": "OPEN" }
```
Status values: `OPEN`, `CLOSED`, `PAUSED`

#### View all tokens in a queue
GET /api/queues/{queueId}/tokens
Authorization: Bearer <providerToken>

Returns tokens grouped by status: `waiting`, `serving`, `done`, `skipped`, `noShow`.

#### Update token status
PUT /api/tokens/{tokenId}/status
Authorization: Bearer <providerToken>
```json
{ "status": "SERVING" }
```

Valid transitions:
WAITING  → SERVING   (call the customer)
WAITING  → SKIPPED   (skip without calling)
SERVING  → DONE      (service complete)
SERVING  → NO_SHOW   (customer didn't show)
SERVING  → SKIPPED   (dismiss after calling)

#### Get queue stats
GET /api/queues/{queueId}/stats
Authorization: Bearer <providerToken>

Returns today's stats: `totalServed`, `totalNoShows`, `avgWaitTimeMinutes`,
`currentQueueLength`, `peakHour`.

---

### Customer Endpoints (`ROLE_CUSTOMER` only)

#### List open queues
GET /api/queues/open
Authorization: Bearer <customerToken>

Returns all `OPEN` queues with current length and estimated wait time.

#### Join a queue
POST /api/queues/{queueId}/join
Authorization: Bearer <customerToken>

Returns:
```json
{
  "data": {
    "tokenId": 1,
    "tokenNumber": 1,
    "position": 3,
    "estimatedWaitMinutes": 16
  }
}
```

#### Check position
GET /api/tokens/{tokenId}/position
Authorization: Bearer <customerToken>

#### Leave queue
DELETE /api/tokens/{tokenId}/leave
Authorization: Bearer <customerToken>

Only works if token is `WAITING`. Cannot leave once `SERVING`.

#### Subscribe to live updates (SSE)
GET /api/queues/{queueId}/live
Authorization: Bearer <customerToken>

Returns a persistent `text/event-stream`. Events received:

| Event name | Trigger |
|---|---|
| `connected` | Immediately on subscribe |
| `position-update` | When any token ahead moves |
| `queue-update` | When queue is CLOSED or PAUSED |

Event payload:
```json
{
  "position": 2,
  "estimatedWaitMinutes": 8,
  "status": "WAITING",
  "message": "Queue updated. You are now at position 2"
}
```

---

### Error Responses

| HTTP Status | Scenario |
|---|---|
| `400` | Validation failure, invalid status transition |
| `401` | Missing or invalid JWT token |
| `403` | Wrong role, or accessing another provider's queue |
| `404` | Queue or token not found |
| `409` | Duplicate join, email already registered |
| `422` | Joining a closed or paused queue |
| `500` | Unexpected server error |

All errors follow the same format:
```json
{ "success": false, "message": "Description of what went wrong" }
```

---

## Business Rules

**ETA Formula**
waitMinutes = (position - 1) × avgServiceTimeMinutes
Position 1 = 0 minutes. Position 3 with 8 min avg = 16 minutes.

**No-Show Auto-Detection**
Runs every 2 minutes. Any token in `SERVING` state where
`(now - calledAt) > avgServiceTimeMinutes × 2` is automatically
marked `NO_SHOW`. Remaining customers receive position updates via SSE.

**Duplicate Join Prevention**
A customer cannot join the same queue twice while their token is
`WAITING` or `SERVING`. Once `DONE`, `SKIPPED`, or `NO_SHOW`,
they may rejoin.

**Queue Ownership**
Providers can only modify their own queues. Attempting to modify
another provider's queue returns `403`.

---

## Redis Cache Keys

| Key pattern | TTL | Invalidated by |
|---|---|---|
| `queue:{id}:waiting_count` | 60 seconds | Token join, leave, status change |
| `queue:{id}:avg_service_time` | 5 minutes | Queue settings update |

---

## Dev-Only Endpoints

Available when `spring.profiles.active=default` or `dev`.
Remove or restrict before production deployment.
GET    /api/dev/cache?pattern=queue:*   Inspect Redis cache entries
DELETE /api/dev/cache/{key}             Manually evict a cache key
POST   /api/dev/schedulers/no-show      Trigger no-show detection immediately
POST   /api/dev/schedulers/daily-stats  Trigger daily stats persistence immediately

---

## Running Tests

```bash
# Unit + integration tests
mvn test

# Skip tests during build (Docker build uses this)
mvn clean package -DskipTests
```

---

## Stopping the Application

```bash
# Stop containers, keep data
docker-compose down

# Stop containers, delete all data (fresh start)
docker-compose down -v

# Stop only the app (keep MySQL and Redis running)
docker-compose stop app
```

---

## Generating a Secure JWT Secret

The default JWT secret in `.env` works for development.
For production, generate a proper secret:

```bash
openssl rand -base64 32
```

Paste the output as the value of `JWT_SECRET` in your `.env`.

---

## Project Structure
    smart-queue-management/
    ├── Dockerfile
    ├── docker-compose.yml
    ├── .env.example
    ├── pom.xml
    ├── docker/
    │   └── mysql/init.sql
    └── src/main/java/com/queuemanagement/
    ├── config/          SecurityConfig, RedisConfig, AsyncConfig
    ├── controller/      Auth, Queue, Token, SSE, Health, dev controllers
    ├── dto/             Request and Response DTOs
    ├── entity/          JPA entities + enums
    ├── exception/       Custom exceptions + GlobalExceptionHandler
    ├── repository/      JPA repositories with custom JPQL queries
    ├── scheduler/       NoShowScheduler, DailyStatsScheduler
    ├── security/        JwtUtil, JwtAuthFilter, UserDetailsServiceImpl
    ├── service/         AuthService, QueueService, TokenService,
    │                    StatsService, SseService
    └── util/            ApiResponse, EtaCalculator, SecurityUtils,
QueueMapper, TokenMapper, CacheInspector


.env.example
.env.example (project root — commit this, not .env)
dotenv# Copy this file to .env and fill in your values
# Never commit .env to version control

MYSQL_ROOT_PASSWORD=root
MYSQL_DATABASE=queuedb
MYSQL_USER=queueuser
MYSQL_PASSWORD=queuepass

# Generate a secure secret with: openssl rand -base64 32
JWT_SECRET=404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970
JWT_EXPIRATION_MS=86400000

Postman Collection Guide
How to import and set up
Step 1 — Create a new collection
In Postman: Collections → + → Blank Collection
Name it: Smart Queue Management System
Step 2 — Add collection variables
In the collection → Variables tab, add:
VariableInitial ValueCurrent ValuebaseUrlhttp://localhost:8080http://localhost:8080providerToken(empty)(filled by test script)customerToken(empty)(filled by test script)customer2Token(empty)(filled by test script)queueId(empty)(filled by test script)tokenId(empty)(filled by test script)token2Id(empty)(filled by test script)
Step 3 — Add a folder structure
Create these folders inside the collection:
Smart Queue Management System/
├── 1. Setup
│   ├── Register Provider
│   ├── Register Customer 1
│   └── Register Customer 2
├── 2. Auth
│   ├── Login (Provider)
│   └── Login (Customer)
├── 3. Queue Management (Provider)
│   ├── Create Queue
│   ├── List My Queues
│   ├── Update Queue Status
│   ├── Update Queue Settings
│   └── Get Queue Stats
├── 4. Token Operations (Customer)
│   ├── List Open Queues
│   ├── Join Queue (Customer 1)
│   ├── Join Queue (Customer 2)
│   ├── Check Position
│   └── Leave Queue
├── 5. Provider Token Actions
│   ├── View Queue Tokens
│   ├── Call Token (SERVING)
│   └── Mark Token DONE
├── 6. SSE (Real-time)
│   └── Subscribe to Live Updates
└── 7. Dev Tools
    ├── Health Check
    ├── Inspect Redis Cache
    ├── Trigger No-Show Detection
    └── Trigger Daily Stats

Request specifications with auto-capture scripts
Register Provider
POST {{baseUrl}}/api/auth/register
Body (JSON):
{
  "name": "Dr. Sharma",
  "email": "sharma@clinic.com",
  "password": "password123",
  "role": "PROVIDER"
}
Tests tab:
javascriptconst json = pm.response.json();
pm.test("Registration successful", () => {
    pm.response.to.have.status(201);
    pm.expect(json.success).to.be.true;
});
pm.collectionVariables.set("providerToken", json.data.token);
pm.collectionVariables.set("providerUserId", json.data.userId);

Register Customer 1
POST {{baseUrl}}/api/auth/register
Body (JSON):
{
  "name": "Ravi Kumar",
  "email": "ravi@gmail.com",
  "password": "password123",
  "role": "CUSTOMER"
}
Tests tab:
javascriptconst json = pm.response.json();
pm.test("Registration successful", () => pm.response.to.have.status(201));
pm.collectionVariables.set("customerToken", json.data.token);
pm.collectionVariables.set("customerUserId", json.data.userId);

Register Customer 2
POST {{baseUrl}}/api/auth/register
Body (JSON):
{
  "name": "Priya Patel",
  "email": "priya@gmail.com",
  "password": "password123",
  "role": "CUSTOMER"
}
Tests tab:
javascriptconst json = pm.response.json();
pm.test("Registration successful", () => pm.response.to.have.status(201));
pm.collectionVariables.set("customer2Token", json.data.token);

Create Queue
POST {{baseUrl}}/api/queues
Authorization: Bearer {{providerToken}}
Body (JSON):
{
  "name": "General Consultation",
  "description": "Walk-in consultations with Dr. Sharma",
  "avgServiceTimeMinutes": 8
}
Tests tab:
javascriptconst json = pm.response.json();
pm.test("Queue created", () => pm.response.to.have.status(201));
pm.collectionVariables.set("queueId", json.data.id);

Join Queue (Customer 1)
POST {{baseUrl}}/api/queues/{{queueId}}/join
Authorization: Bearer {{customerToken}}
Tests tab:
javascriptconst json = pm.response.json();
pm.test("Joined queue", () => pm.response.to.have.status(201));
pm.collectionVariables.set("tokenId", json.data.tokenId);

Join Queue (Customer 2)
POST {{baseUrl}}/api/queues/{{queueId}}/join
Authorization: Bearer {{customer2Token}}
Tests tab:
javascriptconst json = pm.response.json();
pm.test("Joined queue", () => pm.response.to.have.status(201));
pm.collectionVariables.set("token2Id", json.data.tokenId);

Call Token (SERVING)
PUT {{baseUrl}}/api/tokens/{{tokenId}}/status
Authorization: Bearer {{providerToken}}
Body (JSON):
{ "status": "SERVING" }
Tests tab:
javascriptpm.test("Token called", () => {
    pm.response.to.have.status(200);
    pm.expect(pm.response.json().data.status).to.equal("SERVING");
});

Subscribe to Live Updates (SSE)
GET {{baseUrl}}/api/queues/{{queueId}}/live
Authorization: Bearer {{customerToken}}

In Postman, set Request type to SSE (top-left dropdown next to the URL bar)
Or keep it as GET and look for the streaming response panel
Expected: first event arrives immediately with name connected


Postman 10+ supports SSE natively. In the response panel, select "Stream" to see events as they arrive. Keep this tab open while triggering status changes in other tabs.


Running the full collection as an automated suite
Use Collection Runner (the ▶ button on the collection):

Click the collection → Run collection
Set Iterations: 1
Set Delay: 500ms (gives the server time between requests)
Deselect the SSE request (it blocks the runner — test it manually)
Click Run Smart Queue Management System

All 20+ requests run in sequence. Each request's Tests tab assertions validate the response. You should see all green.

Automated test assertions to add to every request
Add these to the Tests tab of every request in the collection:
javascript// Response time under 500ms
pm.test("Response time acceptable", () => {
    pm.expect(pm.response.responseTime).to.be.below(500);
});

// Always returns JSON
pm.test("Response is JSON", () => {
    pm.response.to.have.header("Content-Type", /json/);
});

// Always has success field
pm.test("Response has success field", () => {
    pm.expect(pm.response.json()).to.have.property("success");
});


