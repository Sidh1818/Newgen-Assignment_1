package org.example.miniloanoriginationapplication.service;

import org.springframework.stereotype.Component;

/**
 * Test hook for "controlled transaction failure with full rollback".
 * Arm a checkpoint (SUBMIT, DECIDE, CREDIT, DISBURSE, CORE_PUSH); the next transaction that reaches it throws
 * AFTER its database writes, so Spring rolls everything back.
 */
@Component
public class FailureInjector {
    private volatile String armed;

    public void arm(String point) {
        this.armed = point == null ? null : point.trim().toUpperCase();
    }

    public String armedPoint() {
        return armed;
    }

    public void checkpoint(String point) {
        if (armed != null && armed.equals(point)) {
            armed = null; // one-shot
            throw new IllegalStateException("Injected failure at checkpoint " + point + " (transaction rolled back)");
        }
    }
}
