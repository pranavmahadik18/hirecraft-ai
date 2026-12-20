# HireCraft AI

HireCraft is a career-preparation platform with three genuine Gemini-powered tools: a mock interview coach, resume writing assistance, and job-description-aware resume analysis.

## Technology and architecture

- **Backend:** Java 21, Spring Boot 3, Spring Web, Spring Security, Spring Data JPA, Hibernate, Maven.
- **Frontend:** React, Vite, JavaScript, Tailwind CSS and a responsive design system.
- **Database:** MySQL.
- **AI:** Google Gemini REST API, called only from the Spring backend. Gemini JSON is parsed into typed Java records and range/shape-checked before being stored or returned.
- **Documents:** Apache PDFBox reads and generates PDFs; Apache POI reads and generates DOCX files.

The backend uses a conventional layered layout:

- `controller/` — REST endpoints and HTTP contract.
- `service/` — auth, AI orchestration, resume/document workflows, and business rules.
- `repository/` — Spring Data JPA persistence queries.
- `entity/` — Hibernate/MySQL entities.
- `dto/` — validated request/response records.
- `config/` — stateless JWT security, CORS and HTTP client setup.
- `exception/` — consistent API error responses.

The existing React screens and user flows were retained. The API client still calls `/api`; Vite proxies it to Spring Boot. The former Node/Express server and its Mongoose, JWT, upload, and AI dependencies were removed from the project manifest and source tree.

## Requirements

- JDK 21
- Maven 3.8+
- Node.js 20+ and npm (frontend tooling only)
- MySQL 8+
- Gemini API key from Google AI Studio for live AI features

## Run locally (Windows PowerShell)

1. Revoke any Gemini key that has been posted or otherwise exposed, then generate a fresh key in [Google AI Studio](https://aistudio.google.com/app/apikey). Do not reuse the exposed key. Do not paste the new key into chat, a file, or the React frontend.

2. Make sure the MySQL80 service is running. From a VS Code PowerShell terminal at the project root, start the backend with:

   ```powershell
   .\scripts\start-local.ps1
   ```

   On first run, enter the MySQL password at the hidden prompt. The launcher creates a strong JWT secret only if one is not already configured, then stores both values encrypted with Windows DPAPI for the current Windows user under `%LOCALAPPDATA%\HireCraft`. The plaintext values are passed only to the backend process; they are not written to the project, `.env`, or terminal output. The launcher does not create, drop, or modify database records. It uses the confirmed `hirecraft` database and `root` account.

3. In a second VS Code terminal, start the frontend:

   ```powershell
   npm run client:dev
   ```

   The frontend is at `http://localhost:5173`; the API uses the configured `SERVER_PORT` (default `8181`) and Vite proxies `/api` to it. The frontend process does not receive database or JWT secrets. Do not start the app with Code Runner's Java **Run Code** action.

4. Verify the existing account without creating or changing any records. In a second VS Code terminal, run:

   ```powershell
   .\scripts\verify-auth.ps1
   ```

   Enter the existing account password at the hidden prompt. The script tests login and `GET /api/auth/me` through the Vite proxy and never prints the password or JWT. The separate `verify-live.ps1` script is for full AI integration testing; it creates a test account and is not needed for this check.

   The live verification creates a uniquely named test account and persists a mock interview, resume, and two ATS analyses in MySQL. It makes actual Gemini requests (question generation, five answer evaluations, report generation, summary writing, bullet improvement, and PDF/DOCX analysis). It downloads actual PDF and DOCX exports, uploads them for analysis, checks persistence, then deletes only its temporary files. It does **not** mock Gemini. API quota/network access is required.

   If you prefer to configure manually, create the database using MySQL Workbench as documented below, then set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET` (32+ characters), and `GEMINI_API_KEY` in the same shell before starting the API. Enter secrets through local terminal prompts; never place them in frontend variables.

### Manual MySQL Workbench setup

Connect to local MySQL as an administrator and run:

```sql
CREATE DATABASE IF NOT EXISTS hirecraft CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

For local development, set `DB_USERNAME=root` and enter the MySQL password locally. A production deployment should use a separate least-privilege account.

## Environment variables

| Variable | Required | Default | Description |
| --- | --- | --- | --- |
| `SERVER_PORT` | No | `8181` | Spring Boot HTTP port |
| `DB_URL` | Yes | `jdbc:mysql://localhost:3306/hirecraft` | JDBC connection string |
| `DB_USERNAME` | Yes | `root` | Local MySQL account |
| `DB_PASSWORD` | Yes | None | MySQL password; enter locally, do not commit |
| `JWT_SECRET` | Yes | None | At least 32 characters; signs 7-day JWTs |
| `GEMINI_API_KEY` | For AI | None | Fresh server-side Google Gemini key; never put it in React |
| `GEMINI_MODEL` | No | `gemini-3.5-flash-lite` | Gemini model name |
| `CLIENT_ORIGIN` | No | `http://localhost:5173` | CORS allow-listed frontend origin |

`spring.jpa.hibernate.ddl-auto=update` is convenient for local development. For production, manage schema changes with reviewed database migrations and use a least-privilege MySQL account.

## Features

### 1. AI mock interview

Choose role, experience, category, and difficulty. Gemini creates questions based on the selected role; each submitted answer is evaluated for relevance, technical accuracy, communication, missing concepts, and a stronger example answer. The final report summarizes performance, strengths, weaknesses, and practice recommendations. Browser speech recognition is optional, with text entry available everywhere. Sessions and answers are stored per user.

### 2. AI resume builder

Edit personal details, summary, skills, education, work experience, projects, certifications, and achievements. Add/remove entries, switch templates, preview changes, and save to MySQL. Gemini can draft a summary and improve existing bullet wording, with prompts and server-side guardrails against inventing qualifications or results. PDF and DOCX exports are generated by PDFBox and Apache POI on the backend.

### 3. AI ATS resume analyzer

Upload a PDF or DOCX up to 8 MB and paste the target job description. Apache PDFBox/POI extract text in memory; the uploaded file itself is not retained. Gemini returns an estimated compatibility score, score breakdown, matching and missing skills/keywords, formatting/readability feedback, relevant experience notes, weak bullets, and grounded suggestions. Export the analysis as a text report. This estimate is not a score generated by an employer's ATS.

## REST API

All paths start with `/api`. Private endpoints require `Authorization: Bearer <JWT>`. JSON errors use `{ "error": "..." }`. Request validation errors return `400`; missing/invalid authentication returns `401`; missing owned records return `404`; throttling from Gemini is surfaced as `429`.

### Authentication

| Method | Path | Request | Result |
| --- | --- | --- | --- |
| POST | `/auth/register` | `{ "name", "email", "password" }` | `201 { "token", "user" }` |
| POST | `/auth/login` | `{ "email", "password" }` | `{ "token", "user" }` |
| GET | `/auth/me` | — | Current user's profile |
| PATCH | `/auth/me` | `{ "name", "headline" }` | Updated profile |

Passwords must be 8–128 characters and are hashed using BCrypt.

### Mock interviews

| Method | Path | Description |
| --- | --- | --- |
| POST | `/interviews` | Create a session and generate questions; body: `{ "role", "level", "category", "difficulty" }` |
| GET | `/interviews/history` | Current user's history |
| GET | `/interviews/stats` | Completed count and latest report score |
| GET | `/interviews/{id}` | Read an owned session |
| POST | `/interviews/{id}/answer` | Evaluate next answer; body `{ "answer" }` |
| POST | `/interviews/{id}/complete` | Generate final report once all answers are evaluated |

Levels: `Fresher`, `Intermediate`, `Experienced`; categories: `Technical`, `HR`, `Behavioral`, `Mixed`; difficulties: `Easy`, `Medium`, `Hard`.

### Resumes

| Method | Path | Description |
| --- | --- | --- |
| GET | `/resumes` | List current user's resumes |
| GET | `/resumes/{id}` | Get an owned resume |
| POST | `/resumes` | Create `{ "title", "template", "content" }` |
| PUT | `/resumes/{id}` | Update an owned resume |
| DELETE | `/resumes/{id}` | Delete an owned resume |
| GET | `/resumes/stats` | Resume count |
| POST | `/resumes/ai/summary` | Body `{ "role", "details" }`; returns `{ "summary" }` |
| POST | `/resumes/ai/improve` | Body `{ "role", "bullets" }`; returns `{ "bullets", "suggestions" }` |
| POST | `/resumes/export?format=pdf\|docx` | Body `{ "title", "template", "content" }`; downloads the document |

`content` contains `personal`, `education[]`, `skills`, `experience[]`, `projects[]`, `certifications`, and `achievements`. It is stored as validated JSON text in the resume entity.

### ATS analysis

| Method | Path | Description |
| --- | --- | --- |
| POST | `/ats/analyze` | Multipart: `resume` (PDF/DOCX), `jobDescription` (80–12,000 chars), optional `jobTitle` |
| GET | `/ats/history` | Current user's analysis metadata |
| GET | `/ats/stats` | Latest estimate |
| GET | `/ats/{id}` | Read an owned analysis |

## MySQL entities

- **UserEntity** — UUID, unique normalized email, BCrypt password hash, display name/headline, timestamps.
- **InterviewEntity / InterviewQuestionEntity** — owner reference, interview settings and status; ordered questions, submitted answers, per-answer AI evaluation, final report.
- **ResumeEntity** — owner reference, template/title, validated resume JSON, timestamps.
- **AnalysisEntity** — owner reference, filename/title/score and structured analysis JSON. The uploaded document bytes are never persisted.

Private repository lookups include both the record ID and authenticated `userId`, preventing access to another account's records.

## AI integration (mentor explanation)

The React app sends the user's chosen inputs and answers to Spring REST endpoints. A reusable `GeminiService` sends task-specific prompts to Google's `generateContent` endpoint using `GEMINI_API_KEY` held only by the backend. Gemini is instructed to return JSON; Spring deserializes it into typed DTO records and validates required fields and score ranges before storing or displaying anything. Interview question generation and evaluation use the live session/answer; resume suggestions are constrained to user-provided facts; ATS analysis compares extracted document text to the specific job description. A single retry is made for transient network failures and provider 5xx responses; rate limits are surfaced as HTTP 429. If the key is missing, Gemini is unavailable, or its response is invalid, the API reports an explicit error instead of returning demo content.

## Build and tests

```powershell
mvn test
mvn package
npm run build
npm audit
```

`mvn test` uses an in-memory H2 database and mocked Gemini responses for deterministic regression coverage; those tests are **not proof** of live integration. `scripts/verify-live.ps1` requires configured MySQL and Gemini and exercises genuine service calls without mocks. `npm run build` builds the React application; `npm audit` checks its dependencies.

## Deployment

1. Build the client using `npm run build`; publish `dist/` behind a static host or reverse proxy.
2. Package the backend with `mvn package` and run the generated Spring Boot JAR with `java -jar target/hirecraft-api-1.0.0.jar`.
3. Provide MySQL JDBC credentials, a unique 32+ character JWT secret, Gemini key/model, and production `CLIENT_ORIGIN` through the platform's secret manager.
4. Route `/api/**` to the Spring service and serve the frontend from HTTPS. Restrict database network access, use migrations for production schema changes, and never expose backend secrets in the browser bundle.
