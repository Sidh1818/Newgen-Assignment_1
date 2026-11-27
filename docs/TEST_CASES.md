# Test Case Document

Prerequisite: app running on a fresh `loan` database. Use the console (menu numbers in brackets) or the web UI.
Unless stated: PERSONAL, amount 100,000, tenure 12, income 30,000, obligations 0. Record screenshots in the *Evidence* column when you run them.
"Automated" = covered by `LendingRulesTest` (runs without a DB). Set the business date in *Settings* to make date cases repeatable.

| # | Scenario | Steps | Expected | Automated | Evidence |
|---|---|---|---|---|---|
| 1a | PERSONAL amount boundaries | Submit drafts with amount 49,999.99 / 50,000 / 500,000 / 500,000.01 (income high enough, tenure 60 for the last) | 49,999.99 and 500,000.01 -> REJECTED with amount rule; 50,000 and 500,000 -> UNDER_REVIEW | Yes | |
| 1b | Tenure boundaries | tenure 11 / 12 / 60 / 61 | 11 and 61 rejected; 12 and 60 accepted | Yes | |
| 1c | Income boundary | income 19,999.99 / 20,000 | first rejected, second accepted | Yes | |
| 1d | EDUCATION boundaries & co-borrower | amount 99,999.99 / 100,000 / 1,000,000 / 1,000,001; tenure 84 / 85; co-borrower = Yes | out-of-range rejected; co-borrower rejected with "do not allow a co-borrower" | Yes | |
| 2 | Ages 20, 21, 60, 61 | Business date 2026-11-27. DOB 2006-11-27 (20), 2005-11-27 (21), 1966-11-27 (60), 1965-11-27 (61); submit each | 20 and 61 REJECTED ("Age must be between 21 and 60..."); 21 and 60 UNDER_REVIEW. Future DOB refused at customer creation | Yes | |
| 3 | Duplicate mobile / active application | Create two customers with the same mobile; create two DRAFTs (same customer, same product) | 2nd customer refused (mobile already registered). 2nd DRAFT refused (active application exists). After the first is REJECTED or DISBURSED a new one is allowed | DB | |
| 4 | Worked EMI example | PERSONAL 100,000 / 12 months / 12% | EMI 8,884.88 shown in details | Yes | |
| 5 | FOIR boundary | income 30,000; obligations 5,000 / 6,115.12 / 6,115.13 / 7,000 | FOIR 46.28 pass; 50.00 pass; >50 reject; 52.95 reject ("FOIR 52.95% exceeds the maximum of 50%") | Yes | |
| 6 | Invalid transitions | Approve a DRAFT; disburse an UNDER_REVIEW; approve a REJECTED; submit an UNDER_REVIEW; edit a non-DRAFT | each refused with "Invalid status transition" / "Editing is allowed only in DRAFT"; status unchanged | Yes (state map) | |
| 6b | Missing rejection reason | Review -> Reject with blank reason | "A rejection reason is mandatory"; status stays UNDER_REVIEW | DB | |
| 7 | Generated Application Form | Approve, then Credit approval | file `forms/application_form_<no>.html` created; path shown; history row CREDIT_APPROVAL | DB | |
| 8 | Duplicate / repeated disbursement | Disburse an APPROVED case with reference REF1; disburse it again; disburse another case with REF1; disburse a DRAFT | repeat -> "already disbursed"; REF1 reuse -> "reference already used"; DRAFT -> "only from APPROVED". Verify with SQL: `SELECT COUNT(*) FROM disbursements` unchanged | DB | |
| 9 | Controlled failure + rollback | Test tools: arm SUBMIT (then DISBURSE, DECIDE, CORE_PUSH separately); perform that action | error shown; application status unchanged; no new history row; no disbursement / core row; re-try after the one-shot works | DB | |
| 10 | Review ages 2 and 3 days | Submit two applications on business date D; set business date D+2, run utility; then D+3, run utility | at D+2: no alert, OverdueFlag = No; at D+3: alert created, OverdueFlag = Yes, report 4 lists it | Yes (rule) + DB | |
| 11 | Repeat utility, no duplicate alerts | Run utility now 3 times at D+3 | first run `alerts created = 1`, later runs 0; `SELECT COUNT(*) FROM system_alerts WHERE alert_type='REVIEW_OVERDUE'` stays 1; CSV overwritten, not duplicated | DB | |
| 12 | Persistence after restart | Stop and restart the app | customers, applications, history, alerts, disbursements, ng_core_banking all still present | DB | |
| 13 | Core push | Disburse a case, wait <= 15s or run CoreDataPush now | one row in `ng_core_banking`; status EXIT; history CORE_BANKING_PUSH and EXIT; running push again adds nothing | DB | |
| 14 | Reports | Run reports 1-6 | results match data entered (R5 lists each customer once; R6 only customers with > 1 application) | DB (SQL logic checked with sample data) | |

Verification queries: `SELECT status, COUNT(*) FROM loan_applications GROUP BY status;`,
`SELECT * FROM application_history WHERE application_id = ?;`, `SELECT application_id, COUNT(*) FROM ng_core_banking GROUP BY application_id HAVING COUNT(*) > 1;` (must return no rows).
