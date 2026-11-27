package org.example.miniloanoriginationapplication.domain;

import java.math.BigDecimal;

/** Business parameters of one product. All ranges are inclusive. Loaded from configuration. */
public record ProductRule(String product,
                          BigDecimal minAmount, BigDecimal maxAmount,
                          int minTenure, int maxTenure,
                          BigDecimal minIncome,
                          BigDecimal annualRate,
                          boolean coBorrowerAllowed) {
}
