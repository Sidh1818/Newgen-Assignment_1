package org.example.miniloanoriginationapplication.domain;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/** EMI = P x r x (1+r)^n / ((1+r)^n - 1) with r = annual rate / 12 / 100. All BigDecimal, no double. */
public final class EmiCalculator {
    private static final MathContext MC = new MathContext(34, RoundingMode.HALF_EVEN);

    private EmiCalculator() {
    }

    public static BigDecimal emi(BigDecimal principal, BigDecimal annualRatePercent, int months) {
        if (principal == null || annualRatePercent == null || months <= 0 || principal.signum() <= 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        if (annualRatePercent.signum() == 0) {
            return principal.divide(BigDecimal.valueOf(months), 2, RoundingMode.HALF_UP);
        }
        BigDecimal r = annualRatePercent.divide(BigDecimal.valueOf(1200), MC);
        BigDecimal pow = BigDecimal.ONE.add(r).pow(months, MC);
        BigDecimal emi = principal.multiply(r, MC).multiply(pow, MC)
                .divide(pow.subtract(BigDecimal.ONE), MC);
        return emi.setScale(2, RoundingMode.HALF_UP);
    }

    /** FOIR % = (obligations + rounded EMI) / income x 100, kept at 10 decimals for the eligibility comparison. */
    public static BigDecimal foirExact(BigDecimal obligations, BigDecimal roundedEmi, BigDecimal income) {
        return obligations.add(roundedEmi).multiply(BigDecimal.valueOf(100))
                .divide(income, 10, RoundingMode.HALF_UP);
    }
}
