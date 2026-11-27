package org.example.miniloanoriginationapplication.utility;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.example.miniloanoriginationapplication.service.CoreBankingPushService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Background utilities on a ScheduledExecutorService (runs while the application is running):
 * - overdue-review utility once a day at loan.utility.run-time (HH:mm)
 * - CoreDataPush every loan.core-push.interval-seconds ("continuously running")
 */
@Component
public class SchedulerManager {
    private static final Logger LOG = Logger.getLogger(SchedulerManager.class.getName());

    private final OverdueReviewUtility overdue;
    private final CoreBankingPushService corePush;
    private final boolean overdueEnabled;
    private final boolean pushEnabled;
    private final String runTime;
    private final long pushIntervalSeconds;
    private ScheduledExecutorService executor;

    public SchedulerManager(OverdueReviewUtility overdue, CoreBankingPushService corePush,
                            @Value("${loan.utility.enabled:true}") boolean overdueEnabled,
                            @Value("${loan.core-push.enabled:true}") boolean pushEnabled,
                            @Value("${loan.utility.run-time:18:00}") String runTime,
                            @Value("${loan.core-push.interval-seconds:15}") long pushIntervalSeconds) {
        this.overdue = overdue;
        this.corePush = corePush;
        this.overdueEnabled = overdueEnabled;
        this.pushEnabled = pushEnabled;
        this.runTime = runTime;
        this.pushIntervalSeconds = pushIntervalSeconds;
    }

    @PostConstruct
    public void start() {
        executor = Executors.newScheduledThreadPool(2, r -> {
            Thread t = new Thread(r, "loan-scheduler");
            t.setDaemon(true);
            return t;
        });
        if (overdueEnabled) {
            long delay = secondsUntilNext(LocalTime.parse(runTime));
            executor.scheduleAtFixedRate(safe("overdue-review", () -> overdue.run()),
                    delay, TimeUnit.DAYS.toSeconds(1), TimeUnit.SECONDS);
            LOG.info("Overdue review utility scheduled daily at " + runTime + " (first run in " + delay + "s)");
        }
        if (pushEnabled) {
            executor.scheduleWithFixedDelay(safe("core-push", corePush::pushPending),
                    5, pushIntervalSeconds, TimeUnit.SECONDS);
            LOG.info("CoreDataPush utility running every " + pushIntervalSeconds + "s");
        }
    }

    static long secondsUntilNext(LocalTime at) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime next = now.toLocalDate().atTime(at);
        if (!next.isAfter(now)) {
            next = next.plusDays(1);
        }
        return Duration.between(now, next).getSeconds();
    }

    /** An exception escaping a scheduled task would silently cancel all future runs, so always catch. */
    private static Runnable safe(String name, Runnable task) {
        return () -> {
            try {
                task.run();
            } catch (Throwable t) {
                LOG.log(Level.SEVERE, "Scheduled task " + name + " failed: " + t, t);
            }
        };
    }

    @PreDestroy
    public void stop() {
        if (executor != null) {
            executor.shutdownNow();
        }
    }
}
