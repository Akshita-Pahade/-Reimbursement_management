# 💸 ExpenseFlow — Reimbursement Management

Full-stack expense reimbursement platform: **Spring Boot 3 (Java 17+) API** + **React 19 / Vite / Tailwind v4** UI.
Three roles (Admin, Manager, Employee) with a configurable approval engine, OCR receipt scanning and live multi-currency conversion.

## Features
- **Company signup** — country picker sets the company's base currency (bundled country→currency list, no flaky 3rd-party API). One admin per company.
- **Users (admin)** — create users, assign role + manager, create a manager on the fly, "Send password" emails a random password. Forgot-password does the same.
- **Approval rules (admin)** — per user: manager, *manager is approver* (manager reviews first), ordered approvers with *required* flags, *sequential* vs parallel, and *minimum approval percentage*.
- **Employee view** — To submit → Waiting approval → Approved summary, Draft › Waiting approval › Approved stepper, upload a receipt (OCR via tesseract.js fills amount/date/vendor), any currency, read-only after submit, approval history log.
- **Manager view** — approvals inbox with amounts auto-converted to the company currency at today's live rate; approve/reject with comment; history tab.
- **Extras** — dashboard charts, notifications bell, search/filter, CSV export (formula-injection safe), admin force approve/reject, dark mode, JWT auth, validation and consistent error messages.

### Approval logic
| Setting | Behaviour |
|---|---|
| Manager is approver | Manager gets the request first; others only after the manager approves. A manager rejection rejects it. |
| Required approver | Must approve; a rejection from one auto-rejects the expense. |
| Sequential | Approvers act one at a time in listed order. Otherwise all are asked at once. |
| Minimum % | Share of approvers that must approve (blank = 100%). Approved once the share is met and all required approvers agreed; rejected once the share is unreachable. |
| No rule | Goes to the employee's manager (or the admin if none). |

## Run locally
Requires JDK 17+, Maven 3.9+, Node 20+.

```bash
# 1. API (http://localhost:8080) — H2 file database, demo data seeded on first start
cd backend && mvn spring-boot:run

# 2. UI (http://localhost:5173)
cd client && npm install && npm run dev
```
Port 8080 busy? `PORT=8090 mvn spring-boot:run` and `API_TARGET=http://localhost:8090 npm run dev`.

**Demo logins:** `admin@acme.com / admin123` · `manager@acme.com / manager123` · `john@acme.com / manager123` · `alice@acme.com / employee123`
(Alice's rule: Sarah first → John (required) + Mitchell + Andreas in parallel, 60%.)

Emails: without SMTP, mails are printed to the API console. Set `SMTP_HOST, SMTP_PORT, SMTP_USER, SMTP_PASSWORD, MAIL_FROM` to send real ones.

## Configuration (env vars)
`PORT`, `DATABASE_URL`/`DATABASE_USER`/`DATABASE_PASSWORD` (PostgreSQL driver included), `JWT_SECRET` (**set in production**), `CORS_ORIGINS`, `UPLOAD_DIR`, `SEED_DEMO=false`, `VITE_API_URL` (client).

## Tests
`cd backend && mvn test` — covers the approval engine (manager-first, parallel/sequential, required, percentage, override).
