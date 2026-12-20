# 💰 FinSight

![CI](https://github.com/PiyumiRanaweera/finsight/actions/workflows/ci.yml/badge.svg)

**AI-powered personal finance tracker** — Spring Boot 3, React 19, and Gemini AI, with a full fintech design system and dark mode.

Applies enterprise finance domain knowledge from my ERP internship (double-entry accounting,
audit-grade systems) to a consumer product, built end-to-end with professional engineering
practices: full test pyramid, CI/CD with branch protection, and API-first design.

**24 issues shipped across 5 milestones** — every feature followed a real workflow:
issue → feature branch → PR → CI checks → merge.

| Home | Add | Charts | Calendar |
|---|---|---|---|
| ![Home](docs/screenshots/mobile-home.png) | ![Add](docs/screenshots/mobile-add.png) | ![Charts](docs/screenshots/mobile-charts.png) | ![Calendar](docs/screenshots/mobile-calendar.png) |

| Activity | Budgets | Accounts |
|---|---|---|
| ![Activity](docs/screenshots/mobile-activity.png) | ![Budgets](docs/screenshots/mobile-budgets.png) | ![Accounts](docs/screenshots/mobile-accounts.png) |

## ✨ Features

- **📱 Installable, phone-first app** — bottom tabs, slide-up sheets and full-screen launch from the home screen; opens offline without storing financial data on the device
- **Home** — total balance with carry-over across months, monthly budget, top spending and recent activity
- **📊 Charts** — spending or income by category for any month or year, balance by day, 6-month income/expense comparison
- **📅 Calendar** — what came in and went out each day; tap a day to see or add its transactions
- **🏦 Accounts & transfers** — bank, cash, savings, cards and loans with live balances and net worth; transfers never count as income or spending
- **🔔 Notifications** — bill reminders, budget alerts and an optional daily reminder, in the app and as encrypted push messages that arrive while it's closed; asked for after signing in, and disconnected on sign-out
- **🔁 Recurring transactions** — rent, bills, subscriptions and salary added automatically on their dates, with pause and end options; catches up after server downtime without adding anything twice
- **📸 Receipt scanning** — snap a photo, Gemini AI vision extracts amount, merchant, date & category automatically
- **📄 CSV bank statement import** — signed amounts, DR/CR markers or debit/credit columns; duplicates are flagged and every row can be corrected before saving; AI categorizes them all in a single batched call
- **💬 AI chat assistant** — ask questions about your finances ("how much did I spend on groceries?"), answered from your own transaction data, with totals calculated in code rather than by the model
- **🤖 AI auto-categorization & monthly insights** — natural-language analysis of spending patterns
- **Transaction management** — pick an icon, enter an amount and save; separate, customizable expense and income categories, friendly date grouping ("Today", "Yesterday"), month filtering and search, LKR formatting
- **🎯 Savings goals** — targets with progress bars, deadlines, and add-money actions
- **💰 Budgets with smart projections** — one limit for the whole month plus limits per category; month-end forecasting from your daily pace, without multiplying one-off payments like rent, with ON TRACK / AT RISK / OVER states
- **👤 Account management** — editable profile, secure password change (current-password verification)
- **🌙 Dark mode** — follows the phone's setting until you choose
- **Polished UX** — toast notifications, inline form validation powered by structured API errors

## 🏗️ Architecture

```mermaid
flowchart LR
    subgraph Frontend["React 19 + Vite"]
        UI[Tailwind UI<br/>Dark mode]
        AX[Axios client<br/>JWT + silent refresh]
    end

    subgraph Backend["Spring Boot 3 · Java 21"]
        SEC[Spring Security<br/>JWT + rate limiting]
        API[REST API<br/>~45 endpoints]
        ERR[Global exception<br/>handler]
    end

    DB[(PostgreSQL 16)]
    AI[Gemini AI<br/>text + vision]

    UI --> AX
    AX -->|HTTPS| SEC
    SEC --> API
    API -->|JPA| DB
    API -->|REST| AI
```

## 🔐 Security

- **JWT authentication** — BCrypt password hashing, stateless sessions, custom auth filter
- **Refresh token rotation** — 15-minute access tokens; refresh tokens rotate on every use, are stored only as hashes, and are revoked on logout and password change; silent client-side renewal via axios interceptor
- **Rate limiting** — Bucket4j token-bucket on auth endpoints (5 attempts/minute per IP) against brute-force, and on AI endpoints per user
- **User-scoped data access** — every query filtered by owner (IDOR protection by design)
- **Secrets management** — all credentials via environment variables, never committed

## 🧪 Engineering Practices

- **Unit tests** — service layer with JUnit 5 + Mockito
- **Integration tests** — full HTTP flows against real PostgreSQL via **Testcontainers**
- **CI/CD** — GitHub Actions on every PR (backend build + test, frontend lint + test + build, and a start-up check of the full Docker stack); branch protection requires green checks to merge
- **Global exception handling** — consistent `ErrorResponse` contract with per-field validation errors
- **API documentation** — interactive Swagger UI at `/swagger-ui.html` (development only)
- **Health monitoring** — Spring Actuator at `/actuator/health`

## 🛠️ Tech Stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3.5, Spring Security (JWT), Spring Data JPA |
| Frontend | React 19, Vite, Tailwind CSS 4, Recharts, react-hot-toast |
| Database | PostgreSQL 16, Flyway migrations |
| AI | Google Gemini (gemini-2.5-flash — text + vision) |
| Testing | JUnit 5, Mockito, AssertJ, Testcontainers, Vitest, Testing Library |
| Security | JWT (JJWT), BCrypt, Bucket4j rate limiting |
| DevOps | GitHub Actions, Docker Compose, nginx, Caddy (HTTPS) |

## 🚀 Getting Started

### Prerequisites
Java 21, Node.js 22+, PostgreSQL 16, Docker (for integration tests)

### Quickest: Docker

```bash
cp .env.example .env   # fill in DB_PASSWORD and JWT_SECRET; GEMINI_API_KEY is optional
docker compose up -d --build --wait
```

Open http://localhost. To put it on a server with HTTPS, see the [deployment guide](docs/DEPLOYMENT.md).

### For development
1. Create a PostgreSQL database named `finsight`
2. Set environment variables: `DB_PASSWORD`, `JWT_SECRET` (at least 32 characters) and, for AI features, `GEMINI_API_KEY`
3. Backend: `cd finsight-backend && ./mvnw spring-boot:run` → http://localhost:8080
4. Frontend: `cd finsight-frontend && npm install && npm run dev` → http://localhost:5173

> The default database is `localhost:5433/finsight`. Set `DB_URL` if yours differs. Tables are created by Flyway on startup.

### Run tests

```bash
cd finsight-backend
./mvnw test        # Windows: mvnw test

cd ../finsight-frontend
npm test
```

| Layer | What's covered | Tools |
|---|---|---|
| Unit | Authentication, categories (including protection of other users' data), rate limits, CSV formats, budget projections | JUnit 5, Mockito, AssertJ |
| Integration | Full HTTP flows against a **real PostgreSQL** with the real migrations: sessions, token rotation, password change, balances, CSV import, data isolation, error responses | Testcontainers, TestRestTemplate |
| Frontend | Navigation, category deletion, import preview, date handling | Vitest, Testing Library |

> ⚠️ Integration tests require **Docker running** (Testcontainers starts a disposable `postgres:16-alpine` container per run).
> Unit tests run without Docker.

The same suite runs on every pull request via GitHub Actions — `main` is protected and only accepts green builds.

```bash
./mvnw test -Dtest='*ServiceTest,*ParserTest,*ProjectionTest,*FilterTest'   # only the fast unit tests (no Docker needed)
```

## 🗺️ Roadmap

- [x] Savings goals with progress tracking
- [x] Budgets with overspend projections
- [x] Profile & secure password change
- [x] Dark mode
- [x] Refresh token rotation & rate limiting
- [x] 📸 Receipt scanning (Gemini vision)
- [x] 📄 CSV import with batch AI categorization
- [x] 💬 AI chat assistant grounded in user data
- [x] Balance carry-over across months
- [x] 6-month spending trend chart
- [ ] 📅 Calendar view with future pending transactions
- [ ] Recurring transaction detection
- [x] Docker Compose deployment
- [ ] Live demo
- [ ] Password reset by email

---

*Built by [Piyumi Ranaweera](https://github.com/PiyumiRanaweera) — BSc (Hons) IT undergraduate, SLIIT · [Portfolio](https://piyumi-ranaweera.netlify.app)*