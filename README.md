# Mini Loan Origination Application

Java 17 / Spring Boot 4 / MySQL. Takes a customer from loan application to eligibility assessment, review,
credit approval, simulated disbursement and core-banking push. Console menu **and** web UI, one process.

## Run
1. Install MySQL 8.0.16+ (CHECK constraints need it) and Java 17+.
2. Edit `src/main/resources/application.properties` if your MySQL user/password differ from `root` / empty.
3. **Drop any old `loan` database** from earlier experiments (`DROP DATABASE loan;`). `schema.sql` creates everything.
4. `./mvnw spring-boot:run`
   - The console menu appears in the same terminal. Web UI: <http://localhost:8080>.
5. Unit tests: `./mvnw test -Dtest=LendingRulesTest` (no DB needed).

## Layers
| Package | Role |
|---|---|
| `domain` | Pure Java rules: `EmiCalculator`, `EligibilityEngine`, `LoanStatus` (state machine), `IndianFormat`, `ReviewAgeing` |
| `entity` / `repository` | JPA entities and Spring Data repositories (DAO layer, with row-lock query) |
| `service` | Transactional business services (submission, review, credit approval, disbursement, core push, reports) |
| `utility` | `OverdueReviewUtility` + `SchedulerManager` (`ScheduledExecutorService`) |
| `console` | Menu-driven console (`ConsoleRunner`) |
| `controller` + `static/index.html` | REST API and web UI |
| `config` | `BusinessClock` (configurable business date), `ProductRuleProvider` (configurable product rules) |
| `resources/schema.sql`, `resources/sql/reports.sql` | DDL with constraints; six parameterised reports (copies in `docs/`) |

## Key behaviours
* **Stages**: DRAFT -> UNDER_REVIEW -> APPROVED (*CREDIT APPROVAL*) -> DISBURSED (*DISBURSEMENT*) -> CORE_BANKING_PUSH -> EXIT; REJECTED terminal.
* **Configurable**: all product limits, rates, age band, FOIR cap, overdue days, utility run time and business date are in `application.properties`; product rules and business date can also be changed at runtime (console *Settings*, web *Settings*).
* **Integrity enforced by MySQL**: unique mobile, unique application number, one active application per customer+product
  (generated column `active_key`), one disbursement per application, globally unique disbursement reference, unique alert per
  (application, type), unique `ng_core_banking.application_id`.
* **Transactions**: submit, approve/reject, credit approval, disbursement and each core push are single transactions with audit history.
  Console *Test tools* / web *Settings* can arm a one-shot failure to demonstrate full rollback.
* **Utilities**: overdue review runs daily at `loan.utility.run-time` and via *Run Utility Now* (same method). CoreDataPush runs every
  `loan.core-push.interval-seconds`. CSV goes to `./exports/pending_reviews_yyyyMMdd.csv`, application forms to `./forms/`.

## Interpretation notes (assignment text is slightly inconsistent; these are the choices made)
* Reviewer approval moves UNDER_REVIEW -> APPROVED, shown as the CREDIT APPROVAL stage. *Perform credit approval* then generates the
  Application Form and is required before disbursement (`loan.credit-approval-required=false` disables that requirement).
* Page 1 says a rejection is possible from CREDIT APPROVAL as well, so APPROVED -> REJECTED is allowed (reason mandatory).
* Ineligible submission goes DRAFT -> REJECTED directly (history shows `AUTO_REJECTED` with every failed rule).
* Table name is lower-case `ng_core_banking` so it works on case-sensitive MySQL (Linux).
* FOIR is compared unrounded to 50 (so 50.00 passes, 50.004 fails); the stored value is rounded to 2 decimals.
