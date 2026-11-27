package org.example.miniloanoriginationapplication.dto;

import org.example.miniloanoriginationapplication.domain.LoanStatus;
import org.example.miniloanoriginationapplication.entity.LoanApplication;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Build inside a transaction (customer is lazy). */
public record ApplicationDto(Long applicationId, String applicationNumber, Long customerId, String customerName,
                             String mobile, String product, String branchCode, String branchName,
                             BigDecimal requestedAmount, Integer tenureMonths, BigDecimal monthlyIncome,
                             BigDecimal existingMonthlyObligations, boolean coBorrower,
                             BigDecimal annualInterestRate, BigDecimal proposedEmi, BigDecimal foirPercentage,
                             Boolean eligible, String eligibilityReasons, String status, String stage,
                             LocalDateTime createdAt, LocalDateTime submittedAt, LocalDateTime decidedAt,
                             String reviewerCode, String decisionReason, BigDecimal approvedAmount,
                             LocalDateTime creditApprovedAt, String applicationFormPath) {

    public static ApplicationDto from(LoanApplication a) {
        return new ApplicationDto(a.getApplicationId(), a.getApplicationNumber(),
                a.getCustomer().getCustomerId(), a.getCustomer().getName(), a.getCustomer().getMobile(),
                a.getProduct(), a.getBranchCode(), a.getBranchName(), a.getRequestedAmount(),
                a.getTenureMonths(), a.getMonthlyIncome(), a.getExistingMonthlyObligations(), a.isCoBorrower(),
                a.getAnnualInterestRate(), a.getProposedEmi(), a.getFoirPercentage(), a.getEligible(),
                a.getEligibilityReasons(), a.getStatus(), LoanStatus.parse(a.getStatus()).stage(),
                a.getCreatedAt(), a.getSubmittedAt(), a.getDecidedAt(), a.getReviewerCode(),
                a.getDecisionReason(), a.getApprovedAmount(), a.getCreditApprovedAt(), a.getApplicationFormPath());
    }
}
