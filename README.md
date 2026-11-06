# ExpenseFlow — Reimbursement Management System

ExpenseFlow is a full-stack expense reimbursement platform. It consists of a Spring Boot REST API and a React single-page application, and supports three roles (Admin, Manager, Employee) with a configurable multi-approver workflow.

## Features

- **Company registration** — the selected country determines the company's base currency. One admin per company.
- **User management** — the admin creates users, assigns roles and managers, and issues randomly generated passwords by email. A forgot-password flow is also provided.
- **Approval rules** — configured per user: manager, manager-first review, ordered approvers, required approvers, sequential or parallel review, and a minimum approval percentage.
- **Expense lifecycle** — Draft, Waiting approval, Approved or Rejected. Submitted expenses are read-only and carry a complete approval history.
- **Receipt capture** — receipts can be uploaded, and OCR pre-fills the amount, date and vendor.
- **Multi-currency** — expenses may be submitted in any currency and are converted to the company currency at the current exchange rate for approvers.
- **Approvals inbox** — approve or reject with comments, plus a history view.
- **Administration** — company-wide expense view, forced approval or rejection, CSV export, search and filtering, in-app notifications, and light and dark themes.

## Technology Stack

| Layer | Technology |
|---|---|
| Backend | Java 17+, Spring Boot 3.5, Spring Web, Spring Data JPA (Hibernate), Spring Security, Spring Mail, Jakarta Validation |
| Authentication | JWT (jjwt), BCrypt |
| Database | H2 (default, file-based); PostgreSQL driver included |
| Frontend | React 19, Vite, Tailwind CSS v4, React Router 7, Axios |
| OCR | tesseract.js (client-side) |
| Exchange rates | open.er-api.com |
| Testing | JUnit 5, Spring Boot Test |

## Approval Logic

| Setting | Behaviour |
|---|---|
| Manager is an approver | The manager reviews first. Other approvers receive the request only after the manager approves. A manager rejection rejects the request. |
| Required approver | Must approve. A rejection from a required approver rejects the request. |
| Sequential | Approvers act one at a time in the configured order. Otherwise, all approvers are notified at once. |
| Minimum percentage | Share of approvers that must approve (blank means 100%). The request is approved once the share is met and all required approvers have approved, and rejected once the share can no longer be reached. |
| No rule configured | The request is routed to the employee's manager, or to the admin if there is no manager. |

## Getting Started

### Prerequisites

- JDK 17 or later
- Maven 3.9 or later
- Node.js 20 or later

### Backend

```bash
cd backend
mvn spring-boot:run
```

The API is served at `http://localhost:8080`. On first start with an empty database, demo data is created.

### Frontend

```bash
cd client
npm install
npm run dev
```

The application is served at `http://localhost:5173`.

### Demo Accounts

| Role | Email | Password |
|---|---|---|
| Admin | admin@acme.com | admin123 |
| Manager | manager@acme.com | manager123 |
| Approver | john@acme.com | manager123 |
| Employee | alice@acme.com | employee123 |

Demo data can be disabled by setting `SEED_DEMO=false`.

## Configuration

The backend is configured through environment variables.

| Variable | Description | Default |
|---|---|---|
| `PORT` | API port | `8080` |
| `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD` | JDBC connection settings | Local H2 file |
| `JWT_SECRET` | Token signing secret (must be set in production) | Development value |
| `CORS_ORIGINS` | Allowed frontend origins | `http://localhost:5173` |
| `UPLOAD_DIR` | Receipt storage directory | `./uploads` |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASSWORD`, `MAIL_FROM` | Outgoing email settings | Emails are written to the log |
| `SEED_DEMO` | Create demo data on first start | `true` |

The frontend reads `VITE_API_URL` at build time.

## Testing

```bash
cd backend
mvn test
```

The test suite covers the approval engine: manager-first review, parallel and sequential flows, required approvers, percentage thresholds and administrator override.

## Deployment

See [DEPLOYMENT.md](DEPLOYMENT.md).
