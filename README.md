# Mini Loan Origination Application

**A Java and MySQL lending workflow system — from customer onboarding to simulated core banking integration.**

![Java](https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&logoColor=white) ![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4-6DB33F?logo=springboot&logoColor=white) ![MySQL](https://img.shields.io/badge/MySQL-8-4479A1?logo=mysql&logoColor=white) ![Maven](https://img.shields.io/badge/Maven-Build-C71A36?logo=apachemaven&logoColor=white)

Developed as a Java and SQL campus assignment for Newgen. The application models PERSONAL and EDUCATION loan origination with configurable lending policies, financial assessment, reviewer decisions, credit approval, simulated disbursement, audit history and automated core banking transfer. A browser interface and menu-driven console share the same business services and database.

> **Scope:** Educational simulation; no real funds are transferred. Implementation is present in the supplied source; runtime verification is a separate activity.

## Contents

[Features](#features) · [Architecture](#system-architecture) · [Workflow](#loan-lifecycle) · [Database](#database-design) · [Setup](#getting-started) · [API](#rest-api) · [Reports](#sql-reporting) · [Testing](#testing-and-verification)

## Features

- Customer onboarding, unique mobile validation and search by ID, name or mobile.
- Draft loan creation and editing, product-specific eligibility, EMI and FOIR assessment.
- Reviewer approval/rejection, credit approval and generated HTML application forms.
- Full-amount simulated disbursement with unique reference and audit trail.
- Six SQL reports with product, status, branch and date-based analysis.
- Scheduled overdue review alerts, CSV exports and automatic core banking push.
- Configurable business date, product rules and lending policy; controlled failure injection for rollback demonstrations.

## Technology stack

| Layer | Technology |
|---|---|
| Language | Java 17 |
| Backend | Spring Boot (parent version 4.2.0 in supplied `pom.xml`), Spring MVC |
| Persistence | Spring Data JPA, Hibernate, JDBC / JdbcTemplate |
| Database | MySQL 8.0.16+ / InnoDB |
| Frontend | HTML, CSS, vanilla JavaScript, Fetch API |
| Build and testing | Maven Wrapper, JUnit / Spring Boot test support |
| Scheduling | Java ScheduledExecutorService |

## System architecture

![Layered system architecture](docs/images/architecture.png)

The web interface sends JSON requests to REST controllers. The console calls the same services directly. Services enforce business rules and coordinate transactions; JPA repositories handle entity persistence, while `ReportService` uses parameterized SQL through `JdbcTemplate`.

### How the files connect

![Frontend to database request flow](docs/images/connections.png)

For example, creating a customer follows this path: `index.html` → `ApiController` → `CreateCustomerRequest` → `CustomerService` → `Customer` / `CustomerRepository` → MySQL. The saved record is mapped to `CustomerDto` and returned as JSON. Spring dependency injection connects the Java components; `application.properties` configures the database connection.

## Loan lifecycle

![Loan lifecycle and rejection paths](docs/images/workflow.png)

| Stored status | Meaning |
|---|---|
| DRAFT | Editable application |
| UNDER_REVIEW | Eligible, awaiting reviewer decision |
| APPROVED | Reviewer approved; displayed as CREDIT APPROVAL |
| REJECTED | Terminal rejection, with recorded reasons |
| DISBURSED | Simulated disbursement completed |
| CORE_BANKING_PUSH | Core banking processing stage |
| EXIT | Successful completion |

Credit approval is a separate action within `APPROVED`, required before disbursement by default. Ineligible submissions move directly to `REJECTED`; reviewer and credit-stage rejections require a reason. Approval retains requested amount and tenure. These choices reconcile the differing workflow terminology in the assignment.

## Lending policy

| Rule | PERSONAL | EDUCATION |
|---|---:|---:|
| Amount (INR) | 50,000–5,00,000 | 1,00,000–10,00,000 |
| Tenure (months) | 12–60 | 12–84 |
| Minimum monthly net income | 20,000 | 15,000 |
| Annual interest | 12% | 10% |
| Co-borrower allowed | Yes | No |

All product limits are inclusive and configurable. Default age is 21–60 completed years, maximum FOIR is 50%, income must be positive and obligations nonnegative. Only one active application per customer and product is permitted.

**EMI:** `P × r × (1+r)^n / ((1+r)^n − 1)` where `r = annual rate / 1200` and `n` is tenure in months.

**FOIR:** `(existing obligations + rounded EMI) / monthly net income × 100`.

The eligibility comparison uses unrounded FOIR; the stored percentage is rounded to two decimal places. Monetary calculations use `BigDecimal`.

| Worked example (PERSONAL, ₹1,00,000, 12 months, 12%) | Value |
|---|---:|
| EMI | ₹8,884.88 |
| Income | ₹30,000 |
| Obligations ₹5,000 | FOIR 46.28% — eligible |
| Obligations ₹7,000 | FOIR 52.95% — ineligible |

## Database design

![Entity relationship diagram with seven tables](docs/images/database-schema.png)

| Table | Responsibility |
|---|---|
| `customers` | Customer identity, contact and KYC details |
| `loan_applications` | Financial inputs, assessment, status, branch and decisions |
| `disbursements` | Unique application disbursement and reference |
| `application_history` | Action, old/new status, actor, timestamp and remarks |
| `system_alerts` | Persistent alerts, unique per application and type |
| `utility_runs` | Review utility execution results |
| `ng_core_banking` | Simulated core banking customer and disbursement snapshot |

A customer may have many applications. Each application may have many history records and alerts, but at most one disbursement and one core banking record. `utility_runs` is an independent execution log. The generated unique `active_key` enforces one active application per customer/product for DRAFT, UNDER_REVIEW and APPROVED. Foreign keys, CHECK constraints and unique indexes protect data integrity.

The executable schema is [`src/main/resources/schema.sql`](src/main/resources/schema.sql). The original editable ER source is [`docs/er.dot`](docs/er.dot).

## Project structure

```text
MiniLoanOriginationApplication/
├── docs/                     # Design, ER diagram, SQL and test cases
│   └── images/               # README diagrams
├── exports/                  # Generated pending-review CSV files
├── forms/                    # Generated HTML application forms
├── src/
│   ├── main/
│   │   ├── java/org/example/miniloanoriginationapplication/
│   │   │   ├── config/       # BusinessClock, ProductRuleProvider
│   │   │   ├── console/      # ConsoleRunner, ConsoleIO
│   │   │   ├── controller/   # REST API and exception handling
│   │   │   ├── domain/       # Eligibility, EMI, state machine
│   │   │   ├── dto/          # Request and response objects
│   │   │   ├── entity/       # JPA table mappings
│   │   │   ├── repository/   # Database access
│   │   │   ├── service/      # Business operations and reports
│   │   │   ├── utility/      # Scheduler and overdue review utility
│   │   │   └── MiniLoanOriginationApplication.java
│   │   └── resources/
│   │       ├── application.properties
│   │       ├── schema.sql
│   │       ├── sql/reports.sql
│   │       └── static/index.html
│   └── test/                 # Lending rules and application tests
├── pom.xml
├── mvnw / mvnw.cmd
└── README.md
```

## Getting started

### Prerequisites

Install JDK 17 or above, MySQL 8.0.16 or above, and ensure the MySQL service is running. The Maven Wrapper downloads build dependencies; internet access is needed for the initial build.

### Configure MySQL

From the project root, set local environment variables rather than committing credentials. For Windows PowerShell:

```powershell
$env:SPRING_DATASOURCE_URL='jdbc:mysql://127.0.0.1:3306/loan_test?createDatabaseIfNotExist=true&allowPublicKeyRetrieval=true&useSSL=false'
$env:SPRING_DATASOURCE_USERNAME='root'
$env:SPRING_DATASOURCE_PASSWORD='YOUR_LOCAL_PASSWORD'
```

For macOS/Linux use `export` with the same variable names. The default database in the project is `loan`; `loan_test` is recommended for isolated testing. The database user needs appropriate creation and access permissions. The supplied schema initializes tables at startup; it does not migrate existing incompatible schemas. Back up existing data and do not drop a database merely to run the project.

### Start the application

```powershell
.\mvnw.cmd spring-boot:run
```

macOS/Linux:

```bash
./mvnw spring-boot:run
```

Open **http://localhost:8080**. The console menu appears in the terminal when enabled. MySQL uses port 3306 by default.

### Configuration reference

| Property | Default |
|---|---|
| `server.port` | 8080 |
| `loan.business-date` | Blank (today) |
| `loan.console.enabled` | true |
| `loan.utility.enabled` | true |
| `loan.utility.run-time` | 18:00 |
| `loan.utility.export-dir` | ./exports |
| `loan.core-push.enabled` | true |
| `loan.core-push.interval-seconds` | 15 |
| `loan.forms.dir` | ./forms |
| `loan.credit-approval-required` | true |
| `loan.default-branch-code` | BR001 |
| `loan.policy.max-foir` | 50 |
| `loan.policy.overdue-days` | 2 |

Product settings are under `loan.product.personal.*` and `loan.product.education.*`. Business date, product rules and policy can also be changed through runtime Settings. Use dummy customer and KYC data; do not expose this educational application publicly without authentication and production security controls.

## REST API

All routes below use the `/api` prefix.

| Method | Route | Purpose |
|---|---|---|
| POST | `/customers` | Create customer |
| GET | `/customers` | Search customers |
| POST | `/applications` | Create draft |
| GET / PUT | `/applications/{id}` | View / edit application |
| POST | `/applications/{id}/submit` | Assess eligibility |
| POST | `/applications/{id}/approve` | Reviewer approval |
| POST | `/applications/{id}/reject` | Reject with reason |
| POST | `/applications/{id}/credit-approval` | Credit approval |
| POST | `/applications/{id}/disburse` | Simulate disbursement |
| GET | `/applications/{id}/history` | Audit history |
| POST | `/utility/run` | Run review utility |
| GET | `/utility/runs` | Utility execution history |
| POST | `/core-push/run` | Run core banking push |
| GET | `/config` | View configuration |
| PUT | `/config/business-date`, `/config/products`, `/config/policy` | Update runtime settings |
| POST | `/test/arm-failure` | Controlled rollback testing |

## SQL reporting

Queries are stored in [`src/main/resources/sql/reports.sql`](src/main/resources/sql/reports.sql) and executed by `ReportService` using `JdbcTemplate.queryForList`. The web Reports tab and console expose the same report logic.

| Report | GET endpoint (under `/api/reports`) | Output |
|---|---|---|
| Application register | `/register` | Product/status filters, customer, amount, EMI, submission date |
| Product pipeline | `/pipeline` | Counts and totals by product/status and branch/product |
| Disbursements | `/disbursements` | Daily, monthly, quarterly and branch-wise totals |
| Overdue reviews | `/overdue` | Pending reviews older than threshold |
| Customers without disbursement | `/no-disbursement` | Customers with applications but no disbursement |
| Repeat applicants | `/repeat-applicants` | Multiple applications, count and total amount |
| Additional reports | `/core-banking`, `/alerts` | Core records and system alerts |

Example requests (with the application running):

```bash
curl 'http://localhost:8080/api/reports/register?product=PERSONAL&status=UNDER_REVIEW'
curl 'http://localhost:8080/api/reports/pipeline'
curl 'http://localhost:8080/api/reports/disbursements?period=MONTHLY&from=2026-01-01&to=2026-12-31'
```

Reports return JSON to the frontend; they do not require PDF export. CSV export is a separate utility feature.

## Background utilities and transaction integrity

![Scheduled utility processing](docs/images/utilities.png)

The daily review utility exports all pending reviews to `exports/pending_reviews_yyyyMMdd.csv` and creates a persistent `REVIEW_OVERDUE` alert only when waiting time exceeds the configured calendar-day threshold. Repeated runs must not create duplicate alerts. Core push runs at a configurable delay and processes each application in an independent transaction, moving it to EXIT after successful transfer.

Submission, reviewer decisions, credit approval, disbursement and core push use transactional services and audit history. The one-shot failure injector supports checkpoints `SUBMIT`, `DECIDE`, `CREDIT`, `DISBURSE` and `CORE_PUSH` for demonstrating rollback. Database transactions do not automatically roll back filesystem writes such as generated forms or CSV files.

## Testing and verification

Run the lending-rule unit tests without a database:

```powershell
.\mvnw.cmd test "-Dtest=LendingRulesTest"
```

For macOS/Linux: `./mvnw test -Dtest=LendingRulesTest`. For the full test suite, configure a test database and run the wrapper with `test`.

| Verification area | Expected behaviour |
|---|---|
| Age and product boundaries | Inclusive limits; ages 20/61 fail, 21/60 pass |
| EMI and FOIR | Worked example matches; exactly 50% passes |
| Duplicate inputs | Mobile, active application and disbursement constraints enforced |
| Workflow | Invalid transitions and missing rejection reasons blocked |
| Transactions | Controlled failure leaves no partial database changes |
| Reports | UI/API output matches independent SQL queries |
| Review utility | Two days not overdue; three days overdue; no duplicate alerts |
| Core push | No missed or duplicate records; EXIT only after successful push |
| Restart | Persisted records remain available |

These are verification targets, not a claim that tests have passed. Record actual results and screenshots in the test case document before submission.

## Project documentation

| Document | Link |
|---|---|
| Design document | [DESIGN.md](docs/DESIGN.md) |
| ER diagram | [Database diagram](docs/ER_Diagram.png) |
| Database schema | [schema.sql](docs/schema.sql) |
| SQL reports | [reports.sql](docs/reports.sql) |
| Test case document | [TEST_CASES.md](docs/TEST_CASES.md) |

For the final demonstration, show customer creation, an eligible and rejected loan, credit approval, disbursement, core banking transfer, SQL reports, overdue CSV and a controlled rollback. Include a PowerPoint presentation as required by the assignment.

---

*Mini Loan Origination Application — Java and SQL campus assignment.*
