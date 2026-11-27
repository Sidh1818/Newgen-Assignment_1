package org.example.miniloanoriginationapplication.service;

import org.example.miniloanoriginationapplication.config.BusinessClock;
import org.example.miniloanoriginationapplication.config.ProductRuleProvider;
import org.example.miniloanoriginationapplication.domain.BusinessException;
import org.example.miniloanoriginationapplication.domain.EligibilityEngine;
import org.example.miniloanoriginationapplication.domain.LoanStatus;
import org.example.miniloanoriginationapplication.domain.Product;
import org.example.miniloanoriginationapplication.domain.ProductRule;
import org.example.miniloanoriginationapplication.dto.ApplicationDto;
import org.example.miniloanoriginationapplication.dto.CreateApplicationRequest;
import org.example.miniloanoriginationapplication.dto.EditApplicationRequest;
import org.example.miniloanoriginationapplication.dto.HistoryDto;
import org.example.miniloanoriginationapplication.entity.Customer;
import org.example.miniloanoriginationapplication.entity.LoanApplication;
import org.example.miniloanoriginationapplication.repository.ApplicationHistoryRepository;
import org.example.miniloanoriginationapplication.repository.CustomerRepository;
import org.example.miniloanoriginationapplication.repository.LoanApplicationRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Capture, edit, submit, review decision and credit approval.
 * Every state-changing method is ONE database transaction: the application row, its assessment and the audit
 * history are written together and rolled back together on any failure.
 */
@Service
public class LoanApplicationService {
    private static final List<String> ACTIVE = List.of("DRAFT", "UNDER_REVIEW", "APPROVED");

    private final LoanApplicationRepository apps;
    private final CustomerRepository customers;
    private final ApplicationHistoryRepository historyRepo;
    private final HistoryRecorder history;
    private final BusinessClock clock;
    private final ProductRuleProvider rules;
    private final FailureInjector failures;
    private final ApplicationFormService forms;
    private final String defaultBranchCode;
    private final String defaultBranchName;

    public LoanApplicationService(LoanApplicationRepository apps, CustomerRepository customers,
                                  ApplicationHistoryRepository historyRepo, HistoryRecorder history,
                                  BusinessClock clock, ProductRuleProvider rules, FailureInjector failures,
                                  ApplicationFormService forms,
                                  @Value("${loan.default-branch-code:BR001}") String defaultBranchCode,
                                  @Value("${loan.default-branch-name:Head Office}") String defaultBranchName) {
        this.apps = apps;
        this.customers = customers;
        this.historyRepo = historyRepo;
        this.history = history;
        this.clock = clock;
        this.rules = rules;
        this.failures = failures;
        this.forms = forms;
        this.defaultBranchCode = defaultBranchCode;
        this.defaultBranchName = defaultBranchName;
    }

    // ---------------------------------------------------------------- capture

    @Transactional
    public ApplicationDto createDraft(CreateApplicationRequest r, String user) {
        List<String> errors = new ArrayList<>();
        if (r.customerId() == null) {
            errors.add("Customer is required");
        }
        Product product = Product.parse(r.product());
        validateInputs(r.requestedAmount(), r.tenureMonths(), r.monthlyIncome(),
                r.existingMonthlyObligations(), errors);
        if (!errors.isEmpty()) {
            throw new BusinessException("Invalid application data", errors);
        }
        Customer customer = customers.findById(r.customerId())
                .orElseThrow(() -> new BusinessException("Customer not found: " + r.customerId()));
        if (apps.existsByCustomerCustomerIdAndProductAndStatusIn(customer.getCustomerId(), product.name(), ACTIVE)) {
            throw activeDuplicate(product);
        }
        ProductRule rule = rules.get(product.name());

        LoanApplication a = new LoanApplication();
        a.setApplicationNumber("TMP-" + UUID.randomUUID());
        a.setCustomer(customer);
        a.setProduct(product.name());
        a.setBranchCode(blankTo(r.branchCode(), defaultBranchCode));
        a.setBranchName(blankTo(r.branchName(), defaultBranchName));
        a.setRequestedAmount(r.requestedAmount());
        a.setTenureMonths(r.tenureMonths());
        a.setMonthlyIncome(r.monthlyIncome());
        a.setExistingMonthlyObligations(r.existingMonthlyObligations());
        a.setCoBorrower(Boolean.TRUE.equals(r.coBorrower()));
        a.setAnnualInterestRate(rule.annualRate());
        a.setStatus(LoanStatus.DRAFT.name());
        a.setCreatedAt(clock.now());
        try {
            a = apps.saveAndFlush(a);
        } catch (DataIntegrityViolationException e) {
            throw activeDuplicate(product);
        }
        a.setApplicationNumber(String.format("LN%s%06d",
                clock.today().format(DateTimeFormatter.BASIC_ISO_DATE), a.getApplicationId()));
        apps.save(a);
        history.record(a, "CREATED", null, "DRAFT", user, "Draft application created");
        return ApplicationDto.from(a);
    }

    @Transactional
    public ApplicationDto editDraft(Long id, EditApplicationRequest r, String user) {
        LoanApplication a = lock(id);
        if (!LoanStatus.DRAFT.name().equals(a.getStatus())) {
            throw new BusinessException("Editing is allowed only in DRAFT (current status: " + a.getStatus() + ")");
        }
        BigDecimal amount = r.requestedAmount() != null ? r.requestedAmount() : a.getRequestedAmount();
        Integer tenure = r.tenureMonths() != null ? r.tenureMonths() : a.getTenureMonths();
        BigDecimal income = r.monthlyIncome() != null ? r.monthlyIncome() : a.getMonthlyIncome();
        BigDecimal obligations = r.existingMonthlyObligations() != null
                ? r.existingMonthlyObligations() : a.getExistingMonthlyObligations();
        List<String> errors = new ArrayList<>();
        validateInputs(amount, tenure, income, obligations, errors);
        if (!errors.isEmpty()) {
            throw new BusinessException("Invalid application data", errors);
        }
        a.setRequestedAmount(amount);
        a.setTenureMonths(tenure);
        a.setMonthlyIncome(income);
        a.setExistingMonthlyObligations(obligations);
        if (r.coBorrower() != null) {
            a.setCoBorrower(r.coBorrower());
        }
        if (r.branchCode() != null && !r.branchCode().isBlank()) {
            a.setBranchCode(r.branchCode().trim());
        }
        if (r.branchName() != null && !r.branchName().isBlank()) {
            a.setBranchName(r.branchName().trim());
        }
        apps.save(a);
        history.record(a, "EDITED", "DRAFT", "DRAFT", user, "Draft details edited");
        return ApplicationDto.from(a);
    }

    // ---------------------------------------------------------------- submission

    @Transactional
    public ApplicationDto submit(Long id, String user) {
        LoanApplication a = lock(id);
        LoanStatus from = LoanStatus.parse(a.getStatus());
        if (from != LoanStatus.DRAFT) {
            throw new BusinessException("Invalid status transition: " + from + " -> UNDER_REVIEW"
                    + " (only a DRAFT can be submitted)");
        }
        Customer c = a.getCustomer();
        List<String> missing = new ArrayList<>();
        if (c.getName() == null || c.getName().isBlank()) missing.add("Customer name is missing");
        if (c.getDateOfBirth() == null) missing.add("Customer date of birth is missing");
        if (c.getMobile() == null || c.getMobile().isBlank()) missing.add("Customer mobile is missing");
        if (a.getProduct() == null) missing.add("Product is missing");
        if (a.getRequestedAmount() == null) missing.add("Requested amount is missing");
        if (a.getTenureMonths() == null) missing.add("Tenure is missing");
        if (a.getMonthlyIncome() == null) missing.add("Monthly income is missing");
        if (a.getExistingMonthlyObligations() == null) missing.add("Existing obligations are missing");
        if (!missing.isEmpty()) {
            throw new BusinessException("Required data missing - application stays in DRAFT", missing);
        }

        ProductRule rule = rules.get(a.getProduct());
        EligibilityEngine.Assessment as = EligibilityEngine.evaluate(
                new EligibilityEngine.Input(c.getDateOfBirth(), c.getMobile(), a.getRequestedAmount(),
                        a.getTenureMonths(), a.getMonthlyIncome(), a.getExistingMonthlyObligations(),
                        a.isCoBorrower()),
                rule, rules.policy(), clock.today());

        // store the inputs and result used at submission
        a.setAnnualInterestRate(rule.annualRate());
        a.setProposedEmi(as.emi());
        a.setFoirPercentage(as.foir());
        a.setEligible(as.eligible());
        a.setEligibilityReasons(as.eligible() ? "All eligibility rules passed" : String.join("; ", as.failedRules()));
        a.setSubmittedAt(clock.now());

        LoanStatus to = as.eligible() ? LoanStatus.UNDER_REVIEW : LoanStatus.REJECTED;
        LoanStatus.assertTransition(from, to);
        a.setStatus(to.name());
        if (!as.eligible()) {
            a.setDecidedAt(clock.now());
            a.setReviewerCode("SYSTEM");
            a.setDecisionReason(a.getEligibilityReasons());
        }
        apps.save(a);
        history.record(a, as.eligible() ? "SUBMITTED" : "AUTO_REJECTED", from.name(), to.name(), user,
                a.getEligibilityReasons());
        failures.checkpoint("SUBMIT");
        return ApplicationDto.from(a);
    }

    // ---------------------------------------------------------------- reviewer decision

    @Transactional
    public ApplicationDto approve(Long id, String reviewer, String remarks) {
        requireUser(reviewer, "Reviewer code");
        LoanApplication a = lock(id);
        LoanStatus from = LoanStatus.parse(a.getStatus());
        LoanStatus.assertTransition(from, LoanStatus.APPROVED);
        if (from != LoanStatus.UNDER_REVIEW) {
            throw new BusinessException("Invalid status transition: " + from + " -> APPROVED");
        }
        a.setStatus(LoanStatus.APPROVED.name());
        a.setApprovedAmount(a.getRequestedAmount());   // approval retains requested amount and tenure
        a.setReviewerCode(reviewer.trim());
        a.setDecidedAt(clock.now());
        a.setDecisionReason(remarks);
        apps.save(a);
        history.record(a, "APPROVED", from.name(), "APPROVED", reviewer, remarks);
        failures.checkpoint("DECIDE");
        return ApplicationDto.from(a);
    }

    @Transactional
    public ApplicationDto reject(Long id, String reviewer, String reason) {
        requireUser(reviewer, "Reviewer code");
        if (reason == null || reason.isBlank()) {
            throw new BusinessException("A rejection reason is mandatory");
        }
        LoanApplication a = lock(id);
        LoanStatus from = LoanStatus.parse(a.getStatus());
        LoanStatus.assertTransition(from, LoanStatus.REJECTED);
        if (from == LoanStatus.DRAFT) {
            throw new BusinessException("Invalid status transition: DRAFT -> REJECTED by reviewer");
        }
        a.setStatus(LoanStatus.REJECTED.name());
        a.setReviewerCode(reviewer.trim());
        a.setDecidedAt(clock.now());
        a.setDecisionReason(reason.trim());
        apps.save(a);
        history.record(a, "REJECTED", from.name(), "REJECTED", reviewer, reason.trim());
        failures.checkpoint("DECIDE");
        return ApplicationDto.from(a);
    }

    // ---------------------------------------------------------------- credit approval

    /** CREDIT APPROVAL stage: records the credit approval and generates the Application Form document. */
    @Transactional
    public ApplicationDto performCreditApproval(Long id, String user, String remarks) {
        requireUser(user, "User code");
        LoanApplication a = lock(id);
        if (!LoanStatus.APPROVED.name().equals(a.getStatus())) {
            throw new BusinessException("Credit approval is possible only for APPROVED applications (current: "
                    + a.getStatus() + ")");
        }
        if (a.getCreditApprovedAt() != null) {
            throw new BusinessException("Credit approval is already completed for " + a.getApplicationNumber());
        }
        a.setCreditApprovedAt(clock.now());
        apps.save(a);
        history.record(a, "CREDIT_APPROVAL", "APPROVED", "APPROVED", user,
                blankTo(remarks, "Credit approval completed; application form generated"));
        failures.checkpoint("CREDIT");
        a.setApplicationFormPath(forms.generate(a));   // last, so a file failure rolls the whole step back
        apps.save(a);
        return ApplicationDto.from(a);
    }

    // ---------------------------------------------------------------- queries

    @Transactional(readOnly = true)
    public ApplicationDto get(Long id) {
        return ApplicationDto.from(apps.findById(id)
                .orElseThrow(() -> new BusinessException("Application not found: " + id)));
    }

    @Transactional(readOnly = true)
    public List<HistoryDto> history(Long id) {
        if (!apps.existsById(id)) {
            throw new BusinessException("Application not found: " + id);
        }
        return historyRepo.findByApplicationApplicationIdOrderByHistoryIdAsc(id).stream().map(HistoryDto::from).toList();
    }

    /** Accepts a numeric id or an application number such as LN20261127000001. */
    @Transactional(readOnly = true)
    public Long resolveId(String idOrNumber) {
        String s = idOrNumber == null ? "" : idOrNumber.trim();
        if (s.matches("\\d{1,18}")) {
            return Long.parseLong(s);
        }
        return apps.findByApplicationNumber(s)
                .orElseThrow(() -> new BusinessException("Application not found: " + s)).getApplicationId();
    }

    // ---------------------------------------------------------------- helpers

    private LoanApplication lock(Long id) {
        return apps.findForUpdate(id).orElseThrow(() -> new BusinessException("Application not found: " + id));
    }

    private static void validateInputs(BigDecimal amount, Integer tenure, BigDecimal income,
                                       BigDecimal obligations, List<String> errors) {
        if (amount == null || amount.signum() <= 0) errors.add("Requested amount must be positive");
        if (tenure == null || tenure <= 0) errors.add("Tenure must be a whole number of months greater than zero");
        if (income == null || income.signum() <= 0) errors.add("Monthly net income must be positive");
        if (obligations == null || obligations.signum() < 0) errors.add("Existing monthly obligations cannot be negative");
    }

    private static BusinessException activeDuplicate(Product p) {
        return new BusinessException("Customer already has an active " + p
                + " application (DRAFT, UNDER_REVIEW or APPROVED). Another is allowed only after REJECTED or DISBURSED.");
    }

    private static void requireUser(String user, String label) {
        if (user == null || user.isBlank()) {
            throw new BusinessException(label + " is required");
        }
    }

    private static String blankTo(String s, String fallback) {
        return s == null || s.isBlank() ? fallback : s.trim();
    }
}
