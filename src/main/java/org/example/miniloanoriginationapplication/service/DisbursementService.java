package org.example.miniloanoriginationapplication.service;

import org.example.miniloanoriginationapplication.config.BusinessClock;
import org.example.miniloanoriginationapplication.domain.BusinessException;
import org.example.miniloanoriginationapplication.domain.LoanStatus;
import org.example.miniloanoriginationapplication.dto.DisbursementDto;
import org.example.miniloanoriginationapplication.entity.Disbursement;
import org.example.miniloanoriginationapplication.entity.LoanApplication;
import org.example.miniloanoriginationapplication.repository.DisbursementRepository;
import org.example.miniloanoriginationapplication.repository.LoanApplicationRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Service
public class DisbursementService {
    private final LoanApplicationRepository apps;
    private final DisbursementRepository disbursements;
    private final HistoryRecorder history;
    private final BusinessClock clock;
    private final FailureInjector failures;
    private final boolean creditApprovalRequired;

    public DisbursementService(LoanApplicationRepository apps, DisbursementRepository disbursements,
                               HistoryRecorder history, BusinessClock clock, FailureInjector failures,
                               @Value("${loan.credit-approval-required:true}") boolean creditApprovalRequired) {
        this.apps = apps;
        this.disbursements = disbursements;
        this.history = history;
        this.clock = clock;
        this.failures = failures;
        this.creditApprovalRequired = creditApprovalRequired;
    }

    /**
     * APPROVED -> DISBURSED. The disbursement row and the status change/history happen in ONE transaction.
     * Duplicate reference / repeated disbursement are rejected here AND by DB unique constraints.
     */
    @Transactional
    public DisbursementDto disburse(Long applicationId, String reference, String user) {
        if (user == null || user.isBlank()) {
            throw new BusinessException("User code is required");
        }
        LoanApplication a = apps.findForUpdate(applicationId)
                .orElseThrow(() -> new BusinessException("Application not found: " + applicationId));

        if (disbursements.existsByApplicationApplicationId(applicationId)) {
            throw new BusinessException("Application " + a.getApplicationNumber() + " is already disbursed");
        }
        LoanStatus from = LoanStatus.parse(a.getStatus());
        if (from != LoanStatus.APPROVED) {
            throw new BusinessException("Disbursement is allowed only from APPROVED status (current: " + from + ")");
        }
        LoanStatus.assertTransition(from, LoanStatus.DISBURSED);
        if (creditApprovalRequired && a.getCreditApprovedAt() == null) {
            throw new BusinessException("Credit approval must be performed (application form generated) before disbursement");
        }

        String ref = reference == null || reference.isBlank()
                ? "DSB" + clock.today().format(DateTimeFormatter.BASIC_ISO_DATE) + "-"
                  + UUID.randomUUID().toString().substring(0, 8).toUpperCase()
                : reference.trim();
        if (disbursements.existsByReference(ref)) {
            throw new BusinessException("Disbursement reference '" + ref + "' is already used");
        }
        BigDecimal amount = a.getApprovedAmount() != null ? a.getApprovedAmount() : a.getRequestedAmount();

        Disbursement d = new Disbursement();
        d.setApplication(a);
        d.setReference(ref);
        d.setAmount(amount);                       // full approved amount
        d.setDisbursedAt(clock.now());
        try {
            disbursements.saveAndFlush(d);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException("Duplicate disbursement or reference rejected by database constraint");
        }
        a.setStatus(LoanStatus.DISBURSED.name());
        apps.save(a);
        history.record(a, "DISBURSED", from.name(), "DISBURSED", user, "Reference " + ref);
        failures.checkpoint("DISBURSE");
        return new DisbursementDto(a.getApplicationNumber(), a.getCustomer().getCustomerId(),
                a.getCustomer().getName(), amount, ref, d.getDisbursedAt());
    }
}
