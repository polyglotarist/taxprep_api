# TaxPrep

![CI](https://github.com/polyglotarist/taxprep_api/actions/workflows/ci.yml/badge.svg)

Practice management and a secure client portal for a small tax-preparation firm: clients, engagements per tax year, document intake, the preparer → reviewer workflow, invoices and payments, and client messaging, with a REST API and an Angular front end.

> **Status:** feature-complete; runs locally with Docker Compose and as a free [public demo](#public-demo-render--neon) (Render + Neon). AWS deployment (Steps 18–20) is on hold. See the [progress checklist](#progress).
>
> TaxPrep is a demo app with made-up sample data. It does **not** e-file with the IRS: "Filed" and "Accepted" are statuses that staff set by hand.

## The problem

Small tax firms run tax season on email, paper and spreadsheets:

- **Document chasing:** preparers spend hours asking clients for W-2s and 1099s and tracking what is still missing.
- **Unsafe sharing:** Social Security numbers and tax forms travel as email attachments.
- **No visibility:** nobody can see at a glance which returns are waiting on the client, in preparation, in review or filed.
- **Deadline risk:** April 15 and the October 15 extension deadline slip through the cracks.
- **Billing and follow-up:** fees are invoiced by hand, payments are tracked loosely, and clients keep emailing "where is my return?".

TaxPrep gives the firm one place to run the work and gives clients a portal to upload documents, message their preparer, pay and track progress.

## The client's journey

A stranger can go from the public home page to a filed and paid return without staff typing in their data:

| Step | Who | What happens |
| --- | --- | --- |
| 1. Find the firm | Visitor | Home page with how it works, services and starting prices |
| 2. Ask for a price | Client | Creates an account, describes their situation, requests an estimate |
| 3. Answer | Front desk | *New requests*: sends a fixed price (valid 30 days) and picks a preparer, or turns it down with a reason |
| 4. Agree | Client | Accepts the price; the engagement opens at that price and the client signs the engagement letter |
| 5. Documents | Client, preparer | Checklist, uploads, accept or reject |
| 6. Prepare and review | Preparer, reviewer | The preparer enters the result (refund or tax owed); a second person reviews |
| 7. Approve | Client | Sees the result and signs the return. **It can't be filed before that**, and a change after signing needs a new signature |
| 8. File | Preparer | Marks it filed; the invoice is issued automatically |
| 9. Pay | Client | Pays online and gets a receipt |

Online payment uses two built-in test cards (one is always declined) in the `local` and `demo` profiles; no money moves and there is no field for a real card number. With `app.payments.test-mode` off (the default, `prod`) the portal says to pay at the office. A real provider would go behind `PaymentGateway`.

## Roles

| Role | What they do |
| --- | --- |
| `ADMIN` | Manages staff, the service catalog and firm settings; sees every report |
| `PREPARER` | Works assigned returns, requests documents, writes notes |
| `REVIEWER` | Checks finished returns; approves them or sends them back |
| `FRONT_DESK` | Answers estimate requests, onboards clients, books appointments, records payments |
| `CLIENT` | Portal: uploads documents, signs the engagement letter, approves the finished return, messages the preparer, pays, tracks status |

## Features

| Module | What it does |
| --- | --- |
| Service catalog | Services with a code, name and base fee: 1040, 1120, 1065, Schedule C, state return, extension, amended return, planning, audit support, bookkeeping |
| Clients | Individual or business clients, contact details; SSN/EIN stored as last 4 digits only and shown masked; search; anonymise on request |
| Sign-up and estimates | Public price list; clients create their own account (an email already on file is refused, never linked, because emails aren't verified); request, quote, accept, decline, expiry |
| Engagements | Client + service + tax year + assigned preparer; no duplicate engagement for the same client, service and year; status flow `DRAFT → LETTER_SENT → SIGNED → AWAITING_DOCS → IN_PREP → IN_REVIEW → READY_TO_FILE → FILED → ACCEPTED / REJECTED` (or `CANCELED`) with a history of every change; due date April 15, or October 15 on extension |
| Billing | Invoices from the service fee plus extra lines (extra schedules, rush), discounts, payments (card, cash, check), balance due. Filing issues the invoice; clients can pay it with a test card |
| Documents | Required-documents checklist per engagement based on the service; client uploads; staff mark each item `RECEIVED → ACCEPTED` or `REJECTED` with a reason; percent complete |
| Staff | Employees, roles, capacity and current workload; assign and reassign engagements |
| Review | Preparer submits for review; reviewer approves or returns with comments; review queue |
| Messages and appointments | Client ↔ preparer messages per engagement with read receipts; appointments with no double booking of a preparer |
| Angular front end | Staff: engagement board by status, client pages, document checklist, invoices, deadline calendar. Client portal: progress tracker, uploads, messages, payments |

## Tech stack

| Area | Technology |
| --- | --- |
| Language | Java 21 (Amazon Corretto) |
| Framework | Spring Boot 4.2 (Web, Data JPA, Validation, Security, Actuator) |
| Build | Maven (wrapper included) |
| Database | PostgreSQL 16, Flyway migrations |
| API docs | Swagger UI via springdoc-openapi 3 |
| Mapping | MapStruct + Lombok |
| Security | Spring Security with JWT (OAuth2 Resource Server) |
| Front end | Angular 22, Angular Material, Vitest |
| Testing | JUnit 5, Mockito, AssertJ, Testcontainers, REST Assured, JaCoCo (≥ 80% coverage) |
| Containers | Docker, Docker Compose |
| CI | GitHub Actions |

## Prerequisites

- JDK 21 (Amazon Corretto recommended)
- Docker Desktop
- Git
- IntelliJ IDEA (Community Edition works) and DBeaver for database inspection

## Getting started

```bash
git clone https://github.com/polyglotarist/taxprep_api.git
cd taxprep_api
./mvnw compile
```

```bash
cp .env.example .env              # then set POSTGRES_PASSWORD
docker compose up -d postgres     # start PostgreSQL 16 on port 5435
./mvnw spring-boot:run            # Flyway creates and seeds the tables; app on :8082
```

### Whole app in Docker (demo)

```bash
cp .env.example .env              # then set POSTGRES_PASSWORD and APP_JWT_SECRET
docker compose up -d --build      # database + API + Angular at http://localhost:8082
```

### Front end (Angular)

```bash
cd frontend
nvm use                 # Node 24 from frontend/.nvmrc (Angular 22 needs Node >= 22.22)
npm install
npx ng serve            # http://localhost:4200, /api calls are proxied to :8082
```

Sign in with `admin@taxprep.test`, `preparer@taxprep.test`, `preparer2@taxprep.test`, `reviewer@taxprep.test` or `front_desk@taxprep.test`, password `Admin123!`. `client@taxprep.test` (same password) opens the client portal as Maria Lopez. The local profile seeds made-up clients and engagements on first start (`APP_DEMO_DATA=false` to turn it off).

Ports 5435 and 8082 are used so TaxPrep can run next to LuxStay (5432/8080), Tabs (5433) and Gulfshore (5434/8081).

## Production profile

`prod` reads every setting from environment variables, writes JSON log lines and turns Swagger off unless `SWAGGER_ENABLED=true`. Dev users are only seeded in `local`.

```bash
SPRING_PROFILES_ACTIVE=prod DB_HOST=localhost DB_PORT=5435 DB_NAME=taxprep DB_USERNAME=taxprep \
DB_PASSWORD=<your password> APP_JWT_SECRET=$(openssl rand -base64 32) SWAGGER_ENABLED=true \
./mvnw spring-boot:run
```

Health probes for a load balancer: `/actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness` (public).

## Public demo (Render + Neon)

A free, always-available link for testers on phones and desktops: the whole app (API + Angular, one Docker image) on [Render](https://render.com)'s free plan, the database on [Neon](https://neon.tech)'s free Postgres. GitHub Pages can't host it, because it only serves static files and TaxPrep needs its API and database.

The `demo` profile makes a public link safe to share:

| Guardrail | How |
|---|---|
| Made-up data only | The same seed as `local`; a banner on every page and the sign-in page says not to enter real information |
| One-tap sign-in | Buttons for Admin, Preparer, Reviewer, Front desk and Client on the sign-in page |
| Daily reset | Once the data is 24 h old (`APP_DEMO_RESET_AFTER`), every table is dropped, migrated and re-seeded. Checked at start-up and hourly, because free hosts sleep when idle |
| Uploads survive restarts | Files go into Postgres (`app.storage.type=database`), since Render's free disk is wiped on every restart |
| Small uploads | 2 MB per file, 200 MB in total; past that, uploads are refused until the next reset |

`GET /api/v1/demo-info` (public) tells the UI whether it is the demo, when the next reset is, and the upload limit.

### Set it up (once, ~15 minutes)

1. **Neon**: sign up at neon.tech with GitHub → *New project* `taxprep`, Postgres 16, region **AWS US East 1 (N. Virginia)**. On the dashboard, *Connect* shows a string like
   `postgresql://neondb_owner:<password>@ep-xxxx.us-east-1.aws.neon.tech/neondb?sslmode=require`.
   From it you need the host (`ep-xxxx…neon.tech`), database (`neondb`), user (`neondb_owner`) and password. Use the host **without** `-pooler`: the reset needs a direct connection.
2. **Render**: sign up at render.com with GitHub → *New* → *Blueprint* → pick `taxprep_api`. Render reads `render.yaml` and asks for `DB_HOST`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`: paste the Neon values. *Apply*.
3. The first build takes ~10 minutes. The app is then at `https://taxprep-demo.onrender.com` (Render shows the exact URL; it adds a suffix if the name is taken). Send that link to testers.

Every merge to `main` redeploys. Free-plan notes: the app sleeps after 15 minutes without visitors, and the first visit after that takes about a minute to wake it; Neon's free database also sleeps and wakes on its own.

**Custom domain (optional, later):** buy one (~$10–12 a year, e.g. Cloudflare or Porkbun), add it under the Render service's *Settings → Custom Domains*, and create the `CNAME` record Render shows at the registrar. Render issues the HTTPS certificate.

### Try the demo profile locally

```bash
docker run -d --rm --name taxprep-demo-pg -e POSTGRES_DB=taxprep -e POSTGRES_USER=taxprep -e POSTGRES_PASSWORD=demo -p 5499:5432 postgres:16
./mvnw -q package -DskipTests -Djacoco.skip=true
SPRING_PROFILES_ACTIVE=demo DB_HOST=localhost DB_PORT=5499 DB_NAME=taxprep DB_USERNAME=taxprep DB_PASSWORD=demo \
DB_SSLMODE=disable APP_JWT_SECRET=$(openssl rand -base64 32) SERVER_PORT=8090 java -jar target/taxprep-api-*.jar
```

## Logging

Every request gets an `X-Correlation-Id` (reused from the caller or generated), returned in the response and added to every log line.

- `log.info` for business events ("Engagement 42 moved to IN_REVIEW")
- `log.warn` for rejected business rules ("Duplicate engagement for client 7, 1040, 2025")
- `log.error` only for failures someone must act on
- Never log passwords, tokens, SSNs/EINs, bank details or full emails; log ids instead

## Project structure

```
src/main/java/com/taxprep/api/
├── config/        # Security, OpenAPI, CORS configuration
├── controller/    # REST controllers (DTOs in, DTOs out)
├── dto/request/   # Incoming payloads with validation
├── dto/response/  # Outgoing payloads
├── entity/        # JPA entities
├── enums/         # Status and role enums
├── exception/     # Custom exceptions + global handler
├── mapper/        # MapStruct entity <-> DTO mappers
├── repository/    # Spring Data JPA repositories
├── security/      # JWT and user details
└── service/       # Service interfaces
    └── impl/      # Service implementations
```

## Progress

This app follows the step-by-step structure of [LuxStay HMS](https://github.com/polyglotarist/luxstay-hms/tree/main/docs/documentation), the same way [Gulfshore Resort PMS](https://github.com/polyglotarist/gulfshore-resort-pms) does. Steps 1–8 and 16–20 match LuxStay; the business modules are the tax-practice equivalents. Every commit names its step, so the Git history can be replayed to rebuild the app.

- [x] Step 1 – Machine setup
- [x] Step 2 – Project skeleton, GitHub, PR templates
- [x] Step 3 – PostgreSQL with Docker Compose and Flyway
- [x] Step 4 – Foundation code
- [x] Step 5 – Service catalog *(LuxStay: Rooms)*
- [x] Step 6 – CI with GitHub Actions and 80% coverage gate
- [x] Step 7 – JWT security and roles
- [x] Step 8 – Logging and production profile
- [x] Step 9 – Clients *(LuxStay: Guests)*
- [x] Step 10 – Engagements *(LuxStay: Reservations)*
- [x] Step 11 – Billing: invoices and payments
- [x] Step 12 – Documents and intake *(LuxStay: Front desk)*
- [x] Step 13 – Staff and assignment
- [x] Step 14 – Review workflow *(LuxStay: Housekeeping)*
- [x] Step 15 – Messages and appointments *(LuxStay: Dining)*
- [x] Step 25 – Angular front end: staff app and client portal *(built after Step 12 so the demo is clickable early)*
- [x] Step 16 – End-to-end tests
- [x] Step 17 – Production Docker image and full local demo with Docker Compose
- [x] Free public demo – Render + Neon, mobile layout, demo guardrails *(before AWS, at no cost)*
- [x] Client journey – public home page, sign-up, estimates, approval before filing, test payments
- [ ] Steps 18–20 – AWS infrastructure, deploy pipeline, release *(on hold until the end, to avoid AWS charges)*

## Commit convention

Commits follow [Conventional Commits](https://www.conventionalcommits.org/) and reference the build step, so the history reads as a step-by-step log:

```
<type>: Step <n>.<item> – <what was done>
```

Types used: `feat`, `fix`, `build`, `test`, `docs`, `chore`, `ci`, `refactor`.
