package org.example.miniloanoriginationapplication.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** Configurable business date (defaults to today). Business timestamps = business date + current time. */
@Component
public class BusinessClock {
    private volatile LocalDate override;

    public BusinessClock(@Value("${loan.business-date:}") String configured) {
        if (configured != null && !configured.isBlank()) {
            this.override = LocalDate.parse(configured.trim());
        }
    }

    public LocalDate today() {
        LocalDate o = override;
        return o != null ? o : LocalDate.now();
    }

    public LocalDateTime now() {
        return LocalDateTime.of(today(), LocalTime.now());
    }

    /** null resets to the system date. */
    public void set(LocalDate date) {
        this.override = date;
    }

    public boolean isOverridden() {
        return override != null;
    }
}
