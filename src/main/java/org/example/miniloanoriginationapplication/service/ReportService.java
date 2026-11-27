package org.example.miniloanoriginationapplication.service;

import org.example.miniloanoriginationapplication.config.BusinessClock;
import org.example.miniloanoriginationapplication.config.ProductRuleProvider;
import org.example.miniloanoriginationapplication.domain.BusinessException;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Runs the six reports. Queries live in resources/sql/reports.sql and are executed as prepared statements. */
@Service
public class ReportService {
    private final JdbcTemplate jdbc;
    private final BusinessClock clock;
    private final ProductRuleProvider rules;
    private final Map<String, String> queries = new LinkedHashMap<>();

    public ReportService(JdbcTemplate jdbc, BusinessClock clock, ProductRuleProvider rules) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.rules = rules;
        load();
    }

    private void load() {
        try (InputStream in = new ClassPathResource("sql/reports.sql").getInputStream()) {
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            String key = null;
            StringBuilder sql = new StringBuilder();
            for (String line : text.split("\\R")) {
                String t = line.trim();
                if (t.startsWith("-- name:")) {
                    flush(key, sql);
                    key = t.substring("-- name:".length()).trim();
                    sql = new StringBuilder();
                } else if (!t.startsWith("--")) {
                    sql.append(line).append('\n');
                }
            }
            flush(key, sql);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load reports.sql", e);
        }
    }

    private void flush(String key, StringBuilder sql) {
        if (key != null) {
            String s = sql.toString().trim();
            queries.put(key, s.endsWith(";") ? s.substring(0, s.length() - 1) : s);
        }
    }

    private List<Map<String, Object>> run(String key, Object... params) {
        return jdbc.queryForList(queries.get(key), params);
    }

    private static String nz(String s) {
        return s == null ? "" : s.trim().toUpperCase();
    }

    public List<Map<String, Object>> applicationRegister(String product, String status) {
        String p = nz(product);
        String s = nz(status);
        return run("R1_APPLICATION_REGISTER", p, p, s, s);
    }

    public List<Map<String, Object>> pipelineByProductStatus() {
        return run("R2A_PIPELINE_PRODUCT_STATUS");
    }

    public List<Map<String, Object>> pipelineByBranchProduct() {
        return run("R2B_PIPELINE_BRANCH_PRODUCT");
    }

    /** period = DAILY | MONTHLY | QUARTERLY | BRANCHWISE; branch '' = all branches (not used by BRANCHWISE). */
    public List<Map<String, Object>> disbursements(String period, LocalDate from, LocalDate to, String branch) {
        if (from == null || to == null || to.isBefore(from)) {
            throw new BusinessException("A valid date range is required (from <= to)");
        }
        Timestamp f = Timestamp.valueOf(from.atStartOfDay());
        Timestamp t = Timestamp.valueOf(to.plusDays(1).atStartOfDay());   // inclusive end date
        String per = nz(period);
        String b = branch == null ? "" : branch.trim();
        return switch (per) {
            case "DAILY" -> run("R3_DAILY", f, t, b, b);
            case "MONTHLY" -> run("R3_MONTHLY", f, t, b, b);
            case "QUARTERLY" -> run("R3_QUARTERLY", f, t, b, b);
            case "BRANCHWISE" -> run("R3_BRANCHWISE", f, t);
            default -> throw new BusinessException("Period must be DAILY, MONTHLY, QUARTERLY or BRANCHWISE");
        };
    }

    public List<Map<String, Object>> overdueReviews() {
        Date today = Date.valueOf(clock.today());
        return run("R4_OVERDUE_REVIEWS", today, today, rules.policy().overdueDays());
    }

    public List<Map<String, Object>> customersWithoutDisbursement() {
        return run("R5_CUSTOMERS_WITHOUT_DISBURSEMENT");
    }

    public List<Map<String, Object>> repeatApplicants() {
        return run("R6_REPEAT_APPLICANTS");
    }

    /** Generic read-only helpers used by the console / UI for verification. */
    public List<Map<String, Object>> utilityRuns() {
        return jdbc.queryForList("SELECT run_id, started_at, completed_at, result, applications_processed, "
                + "alerts_created, error_message FROM utility_runs ORDER BY run_id DESC LIMIT 10");
    }

    public List<Map<String, Object>> alerts() {
        return jdbc.queryForList("SELECT s.alert_id, a.application_number, s.alert_type, s.created_at "
                + "FROM system_alerts s JOIN loan_applications a ON a.application_id = s.application_id "
                + "ORDER BY s.alert_id");
    }

    public List<Map<String, Object>> coreBanking() {
        return jdbc.queryForList("SELECT customer_id, application_id, customer_name, address, dob, kyc_details, "
                + "approved_amount, disbursed_amount, disbursed_date FROM ng_core_banking ORDER BY id");
    }
}
