# Design Document - Mini Loan Origination

## 1. Architecture
Layered, single Spring Boot process:

```
Console (ConsoleRunner)  /  Web UI (index.html) -> REST (ApiController)
                      |
                   service  (@Transactional business operations)
                      |            \
   domain (pure rules)        utility (scheduler, overdue utility)
                      |
        repository (Spring Data JPA / JdbcTemplate for reports)
                      |
                    MySQL (schema.sql constraints)
```
Business rules live in `domain` with no framework dependency (unit-testable). Services orchestrate and own transactions.

## 2. ER diagram
See `ER_Diagram.png` (source `er.dot`) and `schema.sql`.

## 3. State machine (`LoanStatus`)
| From | Allowed to |
|---|---|
| DRAFT | UNDER_REVIEW (eligible), REJECTED (ineligible) |
| UNDER_REVIEW | APPROVED, REJECTED (reason required) |
| APPROVED (credit approval stage) | DISBURSED, REJECTED (reason required) |
| DISBURSED | CORE_BANKING_PUSH (system only) |
| CORE_BANKING_PUSH | EXIT (system only) |
| REJECTED, EXIT | none (terminal) |

Anything else raises `BusinessException("Invalid status transition: X -> Y")`.

## 4. Financial logic
* `EMI = P*r*(1+r)^n / ((1+r)^n - 1)`, `r = rate/12/100`, `BigDecimal` with a 34-digit MathContext, rounded HALF_UP to 2 decimals.
* `FOIR = (obligations + rounded EMI) / income * 100`; eligible when `<= 50` (compared unrounded). Worked example: EMI 8,884.88; FOIR 46.28% pass, 52.95% fail.
* Amounts are shown as `##,##,###,###.##` via `IndianFormat`.
* Eligibility evaluates **all** rules and returns every failure (age 21-60 completed years, mobile 10 digits, product amount / tenure / income limits inclusive, EDUCATION no co-borrower, FOIR).
  Inputs and results (rate, EMI, FOIR, eligible, reasons) are stored on the application at submission.

## 5. Transactions and concurrency
* Each of submit / decision / credit approval / disbursement / core push is one `@Transactional` method: application row + assessment + history row commit together or not at all.
* `findForUpdate` takes a `PESSIMISTIC_WRITE` row lock so two users or the scheduler cannot move the same case twice.
* `FailureInjector` throws after the DB writes at a named checkpoint to *prove* rollback.
* Core push uses one `REQUIRES_NEW` transaction per case (separate bean `CoreBankingPushWorker`): a failing case rolls back alone, stays DISBURSED and is retried next cycle (nothing missed); lock + status re-check + `UNIQUE(application_id)` (nothing duplicated).

## 6. Database-enforced integrity
| Rule | Mechanism |
|---|---|
| Unique mobile / 10 digits | `UNIQUE(mobile)`, `CHECK mobile REGEXP '^[0-9]{10}$'` |
| One active application per customer+product | generated `active_key` (non-NULL only for DRAFT/UNDER_REVIEW/APPROVED) with `UNIQUE` |
| One disbursement per application / unique reference | `UNIQUE(application_id)`, `UNIQUE(reference)` |
| One alert per application+type | `UNIQUE(application_id, alert_type)` + `INSERT IGNORE` |
| One core-banking row per application | `UNIQUE(application_id)` |
| Valid values | CHECKs on product, status, amount, tenure, income, obligations |

The service layer checks first (friendly messages) and the constraints are the final backstop.

## 7. Utilities
* **Overdue review** (`OverdueReviewUtility`): lists UNDER_REVIEW, overdue when `businessDate - submittedDate > 2` calendar days, inserts one `REVIEW_OVERDUE` alert per application with `INSERT IGNORE` (re-runs add 0), writes `pending_reviews_yyyyMMdd.csv` (`OverdueFlag` Yes/No), records a `utility_runs` row. Never changes application status. Scheduler and *Run Now* call the same `run()`.
* **CoreDataPush** (`CoreBankingPushService`): every N seconds, finds DISBURSED cases -> inserts `ng_core_banking` -> status CORE_BANKING_PUSH -> EXIT, with history rows.
* `SchedulerManager` uses `ScheduledExecutorService`; tasks swallow exceptions so one failure never cancels future runs.

## 8. Reports (`reports.sql`, prepared statements)
R1 register (product/status filters), R2 pipeline (product x status and branch x product), R3 disbursements daily / monthly / quarterly (+ optional branch filter) and branch-wise,
R4 overdue reviews (joins, days waiting), R5 customers without disbursement (`EXISTS` / `NOT EXISTS`, each customer once), R6 repeat applicants (`GROUP BY` + `HAVING`).

## 9. Configuration
`application.properties` -> `ProductRuleProvider` (product rules, policy) and `BusinessClock` (business date). Both can be changed at runtime.
Business timestamps = business date + current time of day.
