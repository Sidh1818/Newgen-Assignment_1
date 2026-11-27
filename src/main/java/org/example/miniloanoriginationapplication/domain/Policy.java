package org.example.miniloanoriginationapplication.domain;

import java.math.BigDecimal;

/** Cross-product lending policy (configurable). */
public record Policy(int minAge, int maxAge, BigDecimal maxFoir, int overdueDays) {
    public static Policy defaults() {
        return new Policy(21, 60, new BigDecimal("50"), 2);
    }
}
