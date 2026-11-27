package org.example.miniloanoriginationapplication.controller;

import org.example.miniloanoriginationapplication.config.BusinessClock;
import org.example.miniloanoriginationapplication.config.ProductRuleProvider;
import org.example.miniloanoriginationapplication.domain.Policy;
import org.example.miniloanoriginationapplication.domain.ProductRule;
import org.example.miniloanoriginationapplication.dto.*;
import org.example.miniloanoriginationapplication.service.*;
import org.example.miniloanoriginationapplication.utility.OverdueReviewUtility;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** REST API used by the web UI (static/index.html). Business logic stays in the services. */
@RestController
@RequestMapping("/api")
public class ApiController {
    private static final String USER_HEADER = "X-User-Code";

    private final CustomerService customers;
    private final LoanApplicationService applications;
    private final DisbursementService disbursements;
    private final ReportService reports;
    private final OverdueReviewUtility overdueUtility;
    private final CoreBankingPushService corePush;
    private final BusinessClock clock;
    private final ProductRuleProvider rules;
    private final FailureInjector failures;

    public ApiController(CustomerService customers, LoanApplicationService applications,
                         DisbursementService disbursements, ReportService reports,
                         OverdueReviewUtility overdueUtility, CoreBankingPushService corePush,
                         BusinessClock clock, ProductRuleProvider rules, FailureInjector failures) {
        this.customers = customers;
        this.applications = applications;
        this.disbursements = disbursements;
        this.reports = reports;
        this.overdueUtility = overdueUtility;
        this.corePush = corePush;
        this.clock = clock;
        this.rules = rules;
        this.failures = failures;
    }

    // customers
    @PostMapping("/customers")
    public CustomerDto createCustomer(@RequestBody CreateCustomerRequest r) {
        return customers.create(r);
    }

    @GetMapping("/customers")
    public List<CustomerDto> searchCustomers(@RequestParam(value = "q", required = false) String q) {
        return customers.search(q);
    }

    // applications
    @PostMapping("/applications")
    public ApplicationDto createApplication(@RequestBody CreateApplicationRequest r,
                                            @RequestHeader(value = USER_HEADER, defaultValue = "WEBUSER") String user) {
        return applications.createDraft(r, user);
    }

    @PutMapping("/applications/{id}")
    public ApplicationDto edit(@PathVariable("id") Long id, @RequestBody EditApplicationRequest r,
                               @RequestHeader(value = USER_HEADER, defaultValue = "WEBUSER") String user) {
        return applications.editDraft(id, r, user);
    }

    @PostMapping("/applications/{id}/submit")
    public ApplicationDto submit(@PathVariable("id") Long id,
                                 @RequestHeader(value = USER_HEADER, defaultValue = "WEBUSER") String user) {
        return applications.submit(id, user);
    }

    @PostMapping("/applications/{id}/approve")
    public ApplicationDto approve(@PathVariable("id") Long id, @RequestBody(required = false) Map<String, String> body,
                                  @RequestHeader(value = USER_HEADER, defaultValue = "REVIEWER") String user) {
        return applications.approve(id, user, body == null ? null : body.get("remarks"));
    }

    @PostMapping("/applications/{id}/reject")
    public ApplicationDto reject(@PathVariable("id") Long id, @RequestBody(required = false) Map<String, String> body,
                                 @RequestHeader(value = USER_HEADER, defaultValue = "REVIEWER") String user) {
        return applications.reject(id, user, body == null ? null : body.get("reason"));
    }

    @PostMapping("/applications/{id}/credit-approval")
    public ApplicationDto creditApproval(@PathVariable("id") Long id,
                                         @RequestBody(required = false) Map<String, String> body,
                                         @RequestHeader(value = USER_HEADER, defaultValue = "CREDIT") String user) {
        return applications.performCreditApproval(id, user, body == null ? null : body.get("remarks"));
    }

    @PostMapping("/applications/{id}/disburse")
    public DisbursementDto disburse(@PathVariable("id") Long id, @RequestBody(required = false) Map<String, String> body,
                                    @RequestHeader(value = USER_HEADER, defaultValue = "DISBURSER") String user) {
        return disbursements.disburse(id, body == null ? null : body.get("reference"), user);
    }

    @GetMapping("/applications/{id}")
    public ApplicationDto get(@PathVariable("id") String idOrNumber) {
        return applications.get(applications.resolveId(idOrNumber));
    }

    @GetMapping("/applications/{id}/history")
    public List<HistoryDto> history(@PathVariable("id") String idOrNumber) {
        return applications.history(applications.resolveId(idOrNumber));
    }

    // reports
    @GetMapping("/reports/register")
    public List<Map<String, Object>> register(@RequestParam(value = "product", required = false) String product,
                                              @RequestParam(value = "status", required = false) String status) {
        return reports.applicationRegister(product, status);
    }

    @GetMapping("/reports/pipeline")
    public Map<String, Object> pipeline() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("byProductStatus", reports.pipelineByProductStatus());
        m.put("byBranchProduct", reports.pipelineByBranchProduct());
        return m;
    }

    @GetMapping("/reports/disbursements")
    public List<Map<String, Object>> disbursementReport(@RequestParam("period") String period,
                                                        @RequestParam("from") LocalDate from,
                                                        @RequestParam("to") LocalDate to,
                                                        @RequestParam(value = "branch", required = false) String branch) {
        return reports.disbursements(period, from, to, branch);
    }

    @GetMapping("/reports/overdue")
    public List<Map<String, Object>> overdue() {
        return reports.overdueReviews();
    }

    @GetMapping("/reports/no-disbursement")
    public List<Map<String, Object>> noDisbursement() {
        return reports.customersWithoutDisbursement();
    }

    @GetMapping("/reports/repeat-applicants")
    public List<Map<String, Object>> repeat() {
        return reports.repeatApplicants();
    }

    @GetMapping("/reports/core-banking")
    public List<Map<String, Object>> core() {
        return reports.coreBanking();
    }

    @GetMapping("/reports/alerts")
    public List<Map<String, Object>> alerts() {
        return reports.alerts();
    }

    // utilities
    @PostMapping("/utility/run")
    public UtilityRunDto runUtility() {
        return overdueUtility.run();
    }

    @GetMapping("/utility/runs")
    public List<Map<String, Object>> runs() {
        return reports.utilityRuns();
    }

    @PostMapping("/core-push/run")
    public Map<String, Object> runCorePush() {
        return Map.of("pushed", corePush.pushPending());
    }

    // configuration
    @GetMapping("/config")
    public Map<String, Object> config() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("businessDate", clock.today());
        m.put("businessDateOverridden", clock.isOverridden());
        m.put("products", rules.all());
        m.put("policy", rules.policy());
        return m;
    }

    @PutMapping("/config/business-date")
    public Map<String, Object> setBusinessDate(@RequestBody Map<String, String> body) {
        String d = body.get("date");
        clock.set(d == null || d.isBlank() ? null : LocalDate.parse(d));
        return Map.of("businessDate", clock.today());
    }

    @PutMapping("/config/products")
    public ProductRule updateProduct(@RequestBody ProductRule rule) {
        rules.update(rule);
        return rule;
    }

    @PutMapping("/config/policy")
    public Policy updatePolicy(@RequestBody Policy policy) {
        rules.updatePolicy(policy);
        return policy;
    }

    @PostMapping("/test/arm-failure")
    public Map<String, Object> armFailure(@RequestBody Map<String, String> body) {
        failures.arm(body.get("point"));
        return Map.of("armed", String.valueOf(failures.armedPoint()));
    }
}
