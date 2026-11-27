package org.example.miniloanoriginationapplication.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;

/** Pure eligibility logic: evaluates EVERY rule and returns all failures, not just the first. */
public final class EligibilityEngine {
    private EligibilityEngine() {
    }

    public record Input(LocalDate dob, String mobile, BigDecimal amount, Integer tenure,
                        BigDecimal income, BigDecimal obligations, boolean coBorrower) {
    }

    public record Assessment(BigDecimal emi, BigDecimal foir, boolean eligible, List<String> failedRules) {
    }

    public static int completedYears(LocalDate dob, LocalDate businessDate) {
        return Period.between(dob, businessDate).getYears();
    }

    public static Assessment evaluate(Input in, ProductRule rule, Policy policy, LocalDate businessDate) {
        List<String> failed = new ArrayList<>();

        // Customer rules
        if (in.dob() == null) {
            failed.add("Date of birth is missing");
        } else if (in.dob().isAfter(businessDate)) {
            failed.add("Date of birth is in the future");
        } else {
            int age = completedYears(in.dob(), businessDate);
            if (age < policy.minAge() || age > policy.maxAge()) {
                failed.add("Age must be between " + policy.minAge() + " and " + policy.maxAge()
                        + " completed years (actual: " + age + ")");
            }
        }
        if (in.mobile() == null || !in.mobile().matches("\\d{10}")) {
            failed.add("Mobile must contain exactly 10 digits");
        }

        // Product rules
        BigDecimal amount = in.amount();
        Integer tenure = in.tenure();
        if (amount == null || amount.compareTo(rule.minAmount()) < 0 || amount.compareTo(rule.maxAmount()) > 0) {
            failed.add(rule.product() + " amount must be between INR " + IndianFormat.amount(rule.minAmount())
                    + " and INR " + IndianFormat.amount(rule.maxAmount()));
        }
        if (tenure == null || tenure < rule.minTenure() || tenure > rule.maxTenure()) {
            failed.add(rule.product() + " tenure must be between " + rule.minTenure() + " and "
                    + rule.maxTenure() + " months");
        }
        BigDecimal income = in.income();
        if (income == null || income.signum() <= 0) {
            failed.add("Monthly net income must be positive");
        } else if (income.compareTo(rule.minIncome()) < 0) {
            failed.add(rule.product() + " minimum monthly net income is INR " + IndianFormat.amount(rule.minIncome()));
        }
        if (in.obligations() == null || in.obligations().signum() < 0) {
            failed.add("Existing monthly obligations cannot be negative");
        }
        if (in.coBorrower() && !rule.coBorrowerAllowed()) {
            failed.add(rule.product() + " loans do not allow a co-borrower");
        }

        // EMI and affordability
        BigDecimal emi = BigDecimal.ZERO.setScale(2);
        BigDecimal foir = null;
        if (amount != null && amount.signum() > 0 && tenure != null && tenure > 0) {
            emi = EmiCalculator.emi(amount, rule.annualRate(), tenure);
        }
        if (income != null && income.signum() > 0 && in.obligations() != null && in.obligations().signum() >= 0) {
            BigDecimal exact = EmiCalculator.foirExact(in.obligations(), emi, income);
            foir = exact.setScale(2, RoundingMode.HALF_UP);
            if (exact.compareTo(policy.maxFoir()) > 0) {
                failed.add("FOIR " + foir.toPlainString() + "% exceeds the maximum of "
                        + policy.maxFoir().stripTrailingZeros().toPlainString() + "%");
            }
        }
        return new Assessment(emi, foir, failed.isEmpty(), List.copyOf(failed));
    }
}
