package org.example.miniloanoriginationapplication.dto;

import java.math.BigDecimal;

public record CreateApplicationRequest(Long customerId, String product, String branchCode, String branchName,
                                       BigDecimal requestedAmount, Integer tenureMonths,
                                       BigDecimal monthlyIncome, BigDecimal existingMonthlyObligations,
                                       Boolean coBorrower) {
}
