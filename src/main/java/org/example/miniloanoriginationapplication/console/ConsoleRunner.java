package org.example.miniloanoriginationapplication.console;

import org.example.miniloanoriginationapplication.config.BusinessClock;
import org.example.miniloanoriginationapplication.config.ProductRuleProvider;
import org.example.miniloanoriginationapplication.domain.BusinessException;
import org.example.miniloanoriginationapplication.domain.IndianFormat;
import org.example.miniloanoriginationapplication.domain.Policy;
import org.example.miniloanoriginationapplication.domain.ProductRule;
import org.example.miniloanoriginationapplication.dto.*;
import org.example.miniloanoriginationapplication.service.*;
import org.example.miniloanoriginationapplication.utility.OverdueReviewUtility;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Menu-driven console. Runs on its own thread so the web server (and schedulers) keep running. */
@Component
public class ConsoleRunner implements ApplicationRunner {
    private final CustomerService customers;
    private final LoanApplicationService applications;
    private final DisbursementService disbursements;
    private final ReportService reports;
    private final OverdueReviewUtility overdue;
    private final CoreBankingPushService corePush;
    private final BusinessClock clock;
    private final ProductRuleProvider rules;
    private final FailureInjector failures;
    private final boolean enabled;
    private final ConsoleIO io = new ConsoleIO();
    private String user = "USER01";

    public ConsoleRunner(CustomerService customers, LoanApplicationService applications,
                         DisbursementService disbursements, ReportService reports, OverdueReviewUtility overdue,
                         CoreBankingPushService corePush, BusinessClock clock, ProductRuleProvider rules,
                         FailureInjector failures, @Value("${loan.console.enabled:true}") boolean enabled) {
        this.customers = customers;
        this.applications = applications;
        this.disbursements = disbursements;
        this.reports = reports;
        this.overdue = overdue;
        this.corePush = corePush;
        this.clock = clock;
        this.rules = rules;
        this.failures = failures;
        this.enabled = enabled;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }
        Thread t = new Thread(this::loop, "console");
        t.start();
    }

    private void loop() {
        System.out.println("\n=== Mini Loan Origination (INR) - web UI: http://localhost:8080 ===");
        try {
            user = io.ask("Enter your user code", user);
            while (true) {
                System.out.println("\n--- MAIN MENU (user " + user + ", business date " + clock.today() + ") ---");
                System.out.println(" 1. Customers          2. Applications     3. Review (approve / reject)");
                System.out.println(" 4. Credit approval    5. Disbursement     6. Reports");
                System.out.println(" 7. Utilities          8. Settings         9. Test tools");
                System.out.println(" 0. Exit");
                String c = io.ask("Choice");
                try {
                    switch (c) {
                        case "1" -> customerMenu();
                        case "2" -> applicationMenu();
                        case "3" -> reviewMenu();
                        case "4" -> creditApproval();
                        case "5" -> disburse();
                        case "6" -> reportMenu();
                        case "7" -> utilityMenu();
                        case "8" -> settingsMenu();
                        case "9" -> testMenu();
                        case "0" -> {
                            System.out.println("Bye. (the web server is still running - press Ctrl+C to stop)");
                            return;
                        }
                        default -> System.out.println("Unknown option.");
                    }
                } catch (BusinessException e) {
                    System.out.println("\n  REJECTED: " + e.getMessage());
                    e.getReasons().forEach(r -> System.out.println("   - " + r));
                } catch (RuntimeException e) {
                    if (ConsoleIO.isEof(e)) {
                        throw e;
                    }
                    System.out.println("\n  ERROR (transaction rolled back): " + e.getMessage());
                }
            }
        } catch (java.util.NoSuchElementException eof) {
            System.out.println("Console input closed - console stopped (web server still running).");
        }
    }

    // ------------------------------------------------------------ customers
    private void customerMenu() {
        System.out.println("1. Create customer  2. Search customers");
        if (io.ask("Choice").equals("1")) {
            CustomerDto c = customers.create(new CreateCustomerRequest(io.ask("Name"), io.askDate("Date of birth"),
                    io.ask("Mobile (10 digits)"), io.ask("Address"), io.ask("KYC details (e.g. PAN)")));
            System.out.println("Created customer ID " + c.customerId());
        } else {
            List<CustomerDto> list = customers.search(io.ask("Search by ID / name / mobile (blank = all)"));
            if (list.isEmpty()) System.out.println("  (none)");
            list.forEach(c -> System.out.printf("  %d | %s | DOB %s | %s | %s%n",
                    c.customerId(), c.name(), c.dateOfBirth(), c.mobile(), c.address()));
        }
    }

    // ------------------------------------------------------------ applications
    private void applicationMenu() {
        System.out.println("1. Create DRAFT  2. Edit DRAFT  3. Submit  4. Show details + history  5. List / register");
        switch (io.ask("Choice")) {
            case "1" -> {
                Long cid = Long.valueOf(io.ask("Customer ID"));
                String product = io.ask("Product (PERSONAL / EDUCATION)");
                String bc = io.ask("Branch code", "BR001");
                String bn = io.ask("Branch name", "Head Office");
                BigDecimal amt = io.askDecimal("Requested amount");
                Integer tenure = io.askWholeNumber("Tenure in months");
                BigDecimal inc = io.askDecimal("Monthly net income");
                BigDecimal obl = io.askDecimal("Existing monthly obligations");
                boolean co = io.confirm("Co-borrower?");
                ApplicationDto a = applications.createDraft(
                        new CreateApplicationRequest(cid, product, bc, bn, amt, tenure, inc, obl, co), user);
                System.out.println("Created DRAFT " + a.applicationNumber() + " (id " + a.applicationId() + ")");
            }
            case "2" -> {
                Long id = applications.resolveId(io.ask("Application ID or number"));
                System.out.println("Leave blank to keep the current value.");
                BigDecimal amt = optDecimal("New requested amount");
                String t = io.ask("New tenure in months (whole number)");
                Integer tenure = t.isEmpty() ? null : Integer.valueOf(t);
                BigDecimal inc = optDecimal("New monthly net income");
                BigDecimal obl = optDecimal("New existing obligations");
                show(applications.editDraft(id, new EditApplicationRequest(null, null, amt, tenure, inc, obl, null), user));
            }
            case "3" -> show(applications.submit(applications.resolveId(io.ask("Application ID or number")), user));
            case "4" -> {
                Long id = applications.resolveId(io.ask("Application ID or number"));
                show(applications.get(id));
                System.out.println("\n  HISTORY");
                for (HistoryDto h : applications.history(id)) {
                    System.out.printf("  %s | %-18s | %s -> %s | %s | %s%n", h.performedAt(), h.action(),
                            h.oldStatus(), h.newStatus(), h.performedBy(), h.remarks() == null ? "" : h.remarks());
                }
            }
            case "5" -> io.table(reports.applicationRegister(io.ask("Product filter (blank = all)"),
                    io.ask("Status filter (blank = all)")));
            default -> System.out.println("Unknown option.");
        }
    }

    private BigDecimal optDecimal(String prompt) {
        String v = io.ask(prompt);
        return v.isEmpty() ? null : new BigDecimal(v.replace(",", ""));
    }

    private void show(ApplicationDto a) {
        System.out.println("\n  Application   : " + a.applicationNumber() + " (id " + a.applicationId() + ")");
        System.out.println("  Status / stage: " + a.status() + " / " + a.stage());
        System.out.println("  Customer      : " + a.customerName() + " (ID " + a.customerId() + ", " + a.mobile() + ")");
        System.out.println("  Product       : " + a.product() + "   Branch: " + a.branchCode() + " " + a.branchName());
        System.out.println("  Amount (INR)  : " + IndianFormat.amount(a.requestedAmount()) + "   Tenure: " + a.tenureMonths() + " months");
        System.out.println("  Income / Oblig: " + IndianFormat.amount(a.monthlyIncome()) + " / "
                + IndianFormat.amount(a.existingMonthlyObligations()) + "   Co-borrower: " + a.coBorrower());
        if (a.proposedEmi() != null) {
            System.out.println("  Rate / EMI    : " + a.annualInterestRate() + "% / " + IndianFormat.amount(a.proposedEmi())
                    + "   FOIR: " + a.foirPercentage() + "%   Eligible: " + a.eligible());
            System.out.println("  Assessment    : " + a.eligibilityReasons());
        }
        if (a.decidedAt() != null) {
            System.out.println("  Decision      : by " + a.reviewerCode() + " on " + a.decidedAt() + " - " + a.decisionReason());
        }
        if (a.approvedAmount() != null) {
            System.out.println("  Approved (INR): " + IndianFormat.amount(a.approvedAmount()));
        }
        if (a.applicationFormPath() != null) {
            System.out.println("  Application form: " + a.applicationFormPath());
        }
    }

    // ------------------------------------------------------------ review / credit / disbursement
    private void reviewMenu() {
        System.out.println("Pending reviews:");
        io.table(reports.applicationRegister("", "UNDER_REVIEW"));
        System.out.println("1. Approve  2. Reject");
        String c = io.ask("Choice");
        if (c.equals("1")) {
            Long id = applications.resolveId(io.ask("Application ID or number"));
            show(applications.approve(id, user, io.ask("Remarks")));
        } else if (c.equals("2")) {
            Long id = applications.resolveId(io.ask("Application ID or number"));
            show(applications.reject(id, user, io.ask("Rejection reason (mandatory)")));
        }
    }

    private void creditApproval() {
        System.out.println("Applications in CREDIT APPROVAL stage (APPROVED):");
        io.table(reports.applicationRegister("", "APPROVED"));
        Long id = applications.resolveId(io.ask("Application ID or number (blank to cancel)"));
        show(applications.performCreditApproval(id, user, io.ask("Remarks")));
    }

    private void disburse() {
        System.out.println("Applications ready for disbursement (APPROVED):");
        io.table(reports.applicationRegister("", "APPROVED"));
        Long id = applications.resolveId(io.ask("Application ID or number"));
        DisbursementDto d = disbursements.disburse(id, io.ask("Disbursement reference (blank = auto-generate)"), user);
        System.out.println("\n  ===== DISBURSEMENT CONFIRMATION =====");
        System.out.println("  Application : " + d.applicationNumber());
        System.out.println("  Customer    : " + d.customerName() + " (ID " + d.customerId() + ")");
        System.out.println("  Amount (INR): " + IndianFormat.amount(d.amount()));
        System.out.println("  Reference   : " + d.reference());
        System.out.println("  Date        : " + d.disbursedAt());
    }

    // ------------------------------------------------------------ reports
    private void reportMenu() {
        System.out.println("1 Application register   2 Product pipeline (product/status + branch/product)");
        System.out.println("3 Disbursements (daily/monthly/quarterly/branch-wise)   4 Overdue reviews");
        System.out.println("5 Customers without disbursement   6 Repeat applicants");
        System.out.println("7 NG_CORE_BANKING contents   8 System alerts");
        switch (io.ask("Choice")) {
            case "1" -> io.table(reports.applicationRegister(io.ask("Product (blank = all)"), io.ask("Status (blank = all)")));
            case "2" -> {
                io.table(reports.pipelineByProductStatus());
                System.out.println();
                io.table(reports.pipelineByBranchProduct());
            }
            case "3" -> {
                String period = io.ask("Period DAILY / MONTHLY / QUARTERLY / BRANCHWISE", "DAILY");
                LocalDate from = io.askDate("From");
                LocalDate to = io.askDate("To");
                String branch = period.equalsIgnoreCase("BRANCHWISE") ? "" : io.ask("Branch code (blank = all)");
                io.table(reports.disbursements(period, from, to, branch));
            }
            case "4" -> io.table(reports.overdueReviews());
            case "5" -> io.table(reports.customersWithoutDisbursement());
            case "6" -> io.table(reports.repeatApplicants());
            case "7" -> io.table(reports.coreBanking());
            case "8" -> io.table(reports.alerts());
            default -> System.out.println("Unknown option.");
        }
    }

    // ------------------------------------------------------------ utilities
    private void utilityMenu() {
        System.out.println("1. Run overdue-review utility NOW  2. Run CoreDataPush NOW  3. Recent utility runs");
        switch (io.ask("Choice")) {
            case "1" -> {
                UtilityRunDto r = overdue.run();
                System.out.println("  Run " + r.runId() + ": " + r.result() + ", pending reviews processed="
                        + r.applicationsProcessed() + ", new alerts=" + r.alertsCreated()
                        + (r.csvFile() != null ? "\n  CSV: " + r.csvFile() : "")
                        + (r.errorMessage() != null ? "\n  Error: " + r.errorMessage() : ""));
            }
            case "2" -> System.out.println("  Cases pushed to NG_CORE_BANKING and moved to EXIT: " + corePush.pushPending());
            case "3" -> io.table(reports.utilityRuns());
            default -> System.out.println("Unknown option.");
        }
    }

    // ------------------------------------------------------------ settings
    private void settingsMenu() {
        System.out.println("1. Set business date  2. Reset business date to today  3. Show product rules/policy");
        System.out.println("4. Change a product rule  5. Change user code");
        switch (io.ask("Choice")) {
            case "1" -> clock.set(io.askDate("Business date"));
            case "2" -> clock.set(null);
            case "3" -> {
                rules.all().forEach(r -> System.out.println("  " + r));
                System.out.println("  " + rules.policy());
            }
            case "4" -> changeRule();
            case "5" -> user = io.ask("User code", user);
            default -> System.out.println("Unknown option.");
        }
        System.out.println("Business date is now " + clock.today());
    }

    private void changeRule() {
        ProductRule r = rules.get(io.ask("Product (PERSONAL / EDUCATION)"));
        System.out.println("Fields: minAmount maxAmount minTenure maxTenure minIncome annualRate  |  policy: minAge maxAge maxFoir overdueDays");
        String f = io.ask("Field");
        String v = io.ask("New value");
        Policy p = rules.policy();
        switch (f) {
            case "minAmount" -> r = new ProductRule(r.product(), new BigDecimal(v), r.maxAmount(), r.minTenure(), r.maxTenure(), r.minIncome(), r.annualRate(), r.coBorrowerAllowed());
            case "maxAmount" -> r = new ProductRule(r.product(), r.minAmount(), new BigDecimal(v), r.minTenure(), r.maxTenure(), r.minIncome(), r.annualRate(), r.coBorrowerAllowed());
            case "minTenure" -> r = new ProductRule(r.product(), r.minAmount(), r.maxAmount(), Integer.parseInt(v), r.maxTenure(), r.minIncome(), r.annualRate(), r.coBorrowerAllowed());
            case "maxTenure" -> r = new ProductRule(r.product(), r.minAmount(), r.maxAmount(), r.minTenure(), Integer.parseInt(v), r.minIncome(), r.annualRate(), r.coBorrowerAllowed());
            case "minIncome" -> r = new ProductRule(r.product(), r.minAmount(), r.maxAmount(), r.minTenure(), r.maxTenure(), new BigDecimal(v), r.annualRate(), r.coBorrowerAllowed());
            case "annualRate" -> r = new ProductRule(r.product(), r.minAmount(), r.maxAmount(), r.minTenure(), r.maxTenure(), r.minIncome(), new BigDecimal(v), r.coBorrowerAllowed());
            case "minAge" -> { rules.updatePolicy(new Policy(Integer.parseInt(v), p.maxAge(), p.maxFoir(), p.overdueDays())); return; }
            case "maxAge" -> { rules.updatePolicy(new Policy(p.minAge(), Integer.parseInt(v), p.maxFoir(), p.overdueDays())); return; }
            case "maxFoir" -> { rules.updatePolicy(new Policy(p.minAge(), p.maxAge(), new BigDecimal(v), p.overdueDays())); return; }
            case "overdueDays" -> { rules.updatePolicy(new Policy(p.minAge(), p.maxAge(), p.maxFoir(), Integer.parseInt(v))); return; }
            default -> throw new BusinessException("Unknown field " + f);
        }
        rules.update(r);
        System.out.println("Updated: " + r);
    }

    // ------------------------------------------------------------ test tools
    private void testMenu() {
        System.out.println("Arm a one-shot failure to demonstrate transaction rollback.");
        System.out.println("Checkpoints: SUBMIT, DECIDE, CREDIT, DISBURSE, CORE_PUSH (blank = disarm). Armed now: " + failures.armedPoint());
        String p = io.ask("Checkpoint");
        failures.arm(p.isEmpty() ? null : p);
        System.out.println("Armed: " + failures.armedPoint() + ". Run that action next, then view history/status to confirm nothing changed.");
    }
}
