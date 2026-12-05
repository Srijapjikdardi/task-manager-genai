# Task Manager API with GenAI Assistant

A task management REST API built with **Java Spring Boot**, plus a separate **Python FastAPI** service that uses the **Anthropic API (Claude)** to summarise a user's tasks and suggest subtasks. The two services run together with Docker Compose.

![CI](https://github.com/Srijapjikdardi/task-manager-genai/actions/workflows/ci.yml/badge.svg)

## Features

- Register and log in; every task request needs a **JWT**.
- Create, read, update and delete tasks, with paging, a status filter (`TODO`, `IN_PROGRESS`, `DONE`) and optional due dates.
- Each user sees **only their own tasks**. Another user's task id returns `404`.
- **AI assistant:** a plain-language summary of your tasks, and suggested subtasks for any task.
- **Mock AI mode:** with no API key, the AI service gives rule-based answers, so the project runs and can be tested for free.
- Every error comes back in the same JSON shape, with field-level validation messages.
- Swagger UI for trying the API in a browser.
- Tests in both services and a Docker end-to-end test, run by GitHub Actions on every push.

## Architecture

```mermaid
flowchart LR
    C[Client<br/>Postman / Swagger UI] -- "JWT" --> A
    subgraph Docker Compose
      A[task-api<br/>Spring Boot :8080] -- JPA --> D[(PostgreSQL)]
      A -- "REST: /summarize, /subtasks" --> B[ai-service<br/>FastAPI :8000]
    end
    B -. "only if ANTHROPIC_API_KEY is set" .-> L[Anthropic API<br/>Claude]
```

- **task-api** (Java 21, Spring Boot 4): REST endpoints, Spring Security with JWT, Spring Data JPA, Bean Validation. Uses H2 for local development and tests, and PostgreSQL in Docker.
- **ai-service** (Python 3.12, FastAPI, Pydantic): an internal service. Only the Task API calls it, and it only receives the logged-in user's own tasks.

## API

| Method | Path | Auth | What it does |
|---|---|---|---|
| POST | `/auth/register` | – | Create account (`username` 3–50 chars, `password` 8–72 chars) |
| POST | `/auth/login` | – | Returns `{ token, tokenType, expiresInMinutes }` |
| POST | `/tasks` | JWT | Create task (`title` required; `description`, `status`, `dueDate` optional) |
| GET | `/tasks?page=0&size=10&status=TODO` | JWT | List my tasks (paged; `size` 1–100) |
| GET | `/tasks/{id}` | JWT | Get one task |
| PUT | `/tasks/{id}` | JWT | Replace title, description, due date (and status if given) |
| PATCH | `/tasks/{id}/status` | JWT | Change only the status |
| DELETE | `/tasks/{id}` | JWT | Delete (`204`) |
| GET | `/tasks/summary` | JWT | AI summary of my first 50 tasks |
| POST | `/tasks/{id}/subtasks` | JWT | AI-suggested subtasks (suggestions only, nothing saved) |

Errors look like this:

```json
{ "timestamp": "2026-12-06T10:00:00Z", "status": 400, "error": "Bad Request",
  "message": "Validation failed", "path": "/tasks", "fieldErrors": { "title": "Title is required" } }
```

If the AI service is down, the AI endpoints return `503` and the rest of the API keeps working.

## Run it

### Everything with Docker (recommended)

```bash
cp .env.example .env          # optional: add ANTHROPIC_API_KEY for real Claude answers
docker compose up --build
```

- Swagger UI: http://localhost:8080/swagger-ui.html → `POST /auth/register`, `POST /auth/login`, click **Authorize**, paste the token.
- AI service docs: http://localhost:8000/docs
- Postman: import [`postman/task-manager.postman_collection.json`](postman/task-manager.postman_collection.json). The Login request saves the token for you.

### Without Docker

```bash
# Terminal 1: AI service (mock mode)
cd ai-service && pip install -r requirements.txt && uvicorn app.main:app --port 8000

# Terminal 2: Task API with H2 database in ./data
cd task-api && ./mvnw spring-boot:run
```

## Tests

| Where | Command | What is covered |
|---|---|---|
| task-api | `cd task-api && ./mvnw verify` | Auth (register, login, bad and expired tokens), task CRUD, paging, filters, validation, user isolation, AI integration against a fake AI server, AI-down → 503 |
| ai-service | `cd ai-service && pip install -r requirements-dev.txt && pytest` | Summary and subtask logic, parsing of model output, API validation, LLM failure → 502 |
| Whole stack | `docker compose up -d && ./scripts/smoke_test.sh` | Register → login → create → patch → filter → AI summary → AI subtasks → Swagger → delete |

GitHub Actions runs all three on every push ([workflow](.github/workflows/ci.yml)).

## Design notes

- **Ownership in the query.** Tasks are always loaded with `findByIdAndOwnerUsername`, so another user's task can't be read or changed even with a guessed id. It returns `404` rather than `403`, so it doesn't reveal that the id exists.
- **Stateless JWT (HS256).** No server sessions. The secret comes from `JWT_SECRET` and must be at least 32 bytes. Tokens expire after 60 minutes by default.
- **Same login error** for a wrong password and an unknown username, so usernames can't be discovered.
- **AI as a separate service.** Python has the better AI tooling and the Java API stays simple. The AI service is replaceable behind two small JSON endpoints, and the Java side has connect and read timeouts.
- **Prompt safety.** Task text is passed to the model as data, with instructions to treat it as data. The AI only ever receives the requesting user's tasks; a test checks this.

## Security notes

- Set `JWT_SECRET` and `DB_PASSWORD` in `.env` for anything beyond local use. Never commit `.env`.
- The AI service has no authentication of its own. It is meant to be reachable only by the Task API. Port `8000` is published in Compose for local inspection only.

## Project structure

```
task-api/      Spring Boot service (controllers, services, JPA entities, security, AI client, tests)
ai-service/    FastAPI service (app/assistant.py has the AI logic; tests/)
postman/       Postman collection
scripts/       smoke_test.sh (end-to-end check)
docker-compose.yml
```
