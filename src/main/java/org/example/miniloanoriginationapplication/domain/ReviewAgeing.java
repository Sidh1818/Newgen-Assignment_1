package org.example.miniloanoriginationapplication.domain;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Review ageing: overdue means MORE than {@code thresholdDays} calendar days since submission. */
public final class ReviewAgeing {
    private ReviewAgeing() {
    }

    public static long daysWaiting(LocalDate submitted, LocalDate businessDate) {
        return ChronoUnit.DAYS.between(submitted, businessDate);
    }

    public static boolean isOverdue(LocalDate submitted, LocalDate businessDate, int thresholdDays) {
        return daysWaiting(submitted, businessDate) > thresholdDays;
    }
}
