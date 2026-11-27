package org.example.miniloanoriginationapplication.dto;

import java.math.BigDecimal;

/** Any null field keeps its current value. */
public record EditApplicationRequest(String branchCode, String branchName,
                                     BigDecimal requestedAmount, Integer tenureMonths,
                                     BigDecimal monthlyIncome, BigDecimal existingMonthlyObligations,
                                     Boolean coBorrower) {
}
