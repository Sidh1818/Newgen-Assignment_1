package org.example.miniloanoriginationapplication.utility;

import org.example.miniloanoriginationapplication.config.BusinessClock;
import org.example.miniloanoriginationapplication.config.ProductRuleProvider;
import org.example.miniloanoriginationapplication.domain.IndianFormat;
import org.example.miniloanoriginationapplication.domain.ReviewAgeing;
import org.example.miniloanoriginationapplication.dto.UtilityRunDto;
import org.example.miniloanoriginationapplication.entity.LoanApplication;
import org.example.miniloanoriginationapplication.entity.UtilityRun;
import org.example.miniloanoriginationapplication.repository.LoanApplicationRepository;
import org.example.miniloanoriginationapplication.repository.UtilityRunRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Daily overdue-review utility. The scheduler and the "Run Utility Now" option both call run() - identical logic.
 * 1. finds UNDER_REVIEW applications  2. creates ONE REVIEW_OVERDUE alert per overdue application (never duplicates)
 * 3. exports all pending reviews to pending_reviews_yyyyMMdd.csv. It never approves or rejects anything.
 */
@Service
public class OverdueReviewUtility {
    public static final String ALERT_TYPE = "REVIEW_OVERDUE";

    private final LoanApplicationRepository apps;
    private final UtilityRunRepository runs;
    private final JdbcTemplate jdbc;
    private final BusinessClock clock;
    private final ProductRuleProvider rules;
    private final Path exportDir;
    private final ReentrantLock lock = new ReentrantLock();

    public OverdueReviewUtility(LoanApplicationRepository apps, UtilityRunRepository runs, JdbcTemplate jdbc,
                                BusinessClock clock, ProductRuleProvider rules,
                                @Value("${loan.utility.export-dir:./exports}") String exportDir) {
        this.apps = apps;
        this.runs = runs;
        this.jdbc = jdbc;
        this.clock = clock;
        this.rules = rules;
        this.exportDir = Paths.get(exportDir);
    }

    public UtilityRunDto run() {
        if (!lock.tryLock()) {
            return new UtilityRunDto(null, clock.now(), clock.now(), "SKIPPED", 0, 0,
                    "Another run is in progress", null);
        }
        UtilityRun run = new UtilityRun();
        run.setStartedAt(clock.now());
        run.setResult("RUNNING");
        String csv = null;
        try {
            run = runs.save(run);
            LocalDate today = clock.today();
            int threshold = rules.policy().overdueDays();
            List<LoanApplication> pending = apps.findWithCustomerByStatus("UNDER_REVIEW");

            int alerts = 0;
            for (LoanApplication a : pending) {
                if (ReviewAgeing.isOverdue(a.getSubmittedAt().toLocalDate(), today, threshold)) {
                    // INSERT IGNORE + UNIQUE(application_id, alert_type): atomic and duplicate-proof on re-runs
                    alerts += jdbc.update(
                            "INSERT IGNORE INTO system_alerts (application_id, alert_type, created_at) VALUES (?,?,?)",
                            a.getApplicationId(), ALERT_TYPE, Timestamp.valueOf(clock.now()));
                }
            }
            csv = export(pending, today, threshold);

            run.setCompletedAt(clock.now());
            run.setResult("SUCCESS");
            run.setApplicationsProcessed(pending.size());
            run.setAlertsCreated(alerts);
        } catch (Exception e) {
            run.setCompletedAt(clock.now());
            run.setResult("FAILED");
            run.setErrorMessage(String.valueOf(e));
        } finally {
            lock.unlock();
        }
        run = runs.save(run);
        return new UtilityRunDto(run.getRunId(), run.getStartedAt(), run.getCompletedAt(), run.getResult(),
                run.getApplicationsProcessed(), run.getAlertsCreated(), run.getErrorMessage(), csv);
    }

    private String export(List<LoanApplication> pending, LocalDate today, int threshold) throws IOException {
        Files.createDirectories(exportDir);
        Path file = exportDir.resolve("pending_reviews_" + today.format(DateTimeFormatter.BASIC_ISO_DATE) + ".csv");
        try (BufferedWriter w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            w.write("ApplicationNumber,CustomerName,Product,RequestedAmount,SubmittedDate,DaysWaiting,OverdueFlag");
            w.newLine();
            for (LoanApplication a : pending) {
                long days = ReviewAgeing.daysWaiting(a.getSubmittedAt().toLocalDate(), today);
                w.write(String.join(",",
                        csv(a.getApplicationNumber()), csv(a.getCustomer().getName()), csv(a.getProduct()),
                        csv(IndianFormat.amount(a.getRequestedAmount())), a.getSubmittedAt().toLocalDate().toString(),
                        String.valueOf(days), days > threshold ? "Yes" : "No"));
                w.newLine();
            }
        }
        return file.toAbsolutePath().toString();
    }

    private static String csv(String s) {
        String v = s == null ? "" : s;
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }
}
