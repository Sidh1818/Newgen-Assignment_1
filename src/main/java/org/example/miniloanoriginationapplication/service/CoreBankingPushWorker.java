package org.example.miniloanoriginationapplication.service;

import org.example.miniloanoriginationapplication.config.BusinessClock;
import org.example.miniloanoriginationapplication.domain.LoanStatus;
import org.example.miniloanoriginationapplication.entity.Customer;
import org.example.miniloanoriginationapplication.entity.Disbursement;
import org.example.miniloanoriginationapplication.entity.LoanApplication;
import org.example.miniloanoriginationapplication.entity.NgCoreBanking;
import org.example.miniloanoriginationapplication.repository.DisbursementRepository;
import org.example.miniloanoriginationapplication.repository.LoanApplicationRepository;
import org.example.miniloanoriginationapplication.repository.NgCoreBankingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Pushes ONE disbursed case. Separate bean so each case gets its own transaction (REQUIRES_NEW). */
@Service
public class CoreBankingPushWorker {
    private static final String USER = "CORE_PUSH";

    private final LoanApplicationRepository apps;
    private final DisbursementRepository disbursements;
    private final NgCoreBankingRepository core;
    private final HistoryRecorder history;
    private final BusinessClock clock;
    private final FailureInjector failures;

    public CoreBankingPushWorker(LoanApplicationRepository apps, DisbursementRepository disbursements,
                                 NgCoreBankingRepository core, HistoryRecorder history, BusinessClock clock,
                                 FailureInjector failures) {
        this.apps = apps;
        this.disbursements = disbursements;
        this.core = core;
        this.history = history;
        this.clock = clock;
        this.failures = failures;
    }

    /**
     * Insert into ng_core_banking and move DISBURSED -> CORE_BANKING_PUSH -> EXIT atomically.
     * Row lock + status re-check + UNIQUE(application_id) => no duplicates; failures roll back, the case stays
     * DISBURSED and is picked up again on the next cycle => nothing is missed.
     *
     * @return true when this call pushed the case
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean pushOne(Long applicationId) {
        LoanApplication a = apps.findForUpdate(applicationId).orElse(null);
        if (a == null || !LoanStatus.DISBURSED.name().equals(a.getStatus())) {
            return false;                          // already handled by another run
        }
        Customer c = a.getCustomer();
        Disbursement d = disbursements.findByApplicationApplicationId(applicationId).orElse(null);
        if (d == null) {
            return false;                          // defensive: DISBURSED without disbursement row
        }
        if (!core.existsByApplicationId(applicationId)) {
            NgCoreBanking row = new NgCoreBanking();
            row.setCustomerId(c.getCustomerId());
            row.setApplicationId(a.getApplicationId());
            row.setCustomerName(c.getName());
            row.setAddress(c.getAddress());
            row.setDob(c.getDateOfBirth());
            row.setKycDetails(c.getKycDetails());
            row.setApprovedAmount(a.getApprovedAmount() != null ? a.getApprovedAmount() : a.getRequestedAmount());
            row.setDisbursedAmount(d.getAmount());
            row.setDisbursedDate(d.getDisbursedAt().toLocalDate());
            row.setPushedAt(clock.now());
            core.saveAndFlush(row);
        }
        a.setStatus(LoanStatus.CORE_BANKING_PUSH.name());
        history.record(a, "CORE_BANKING_PUSH", "DISBURSED", "CORE_BANKING_PUSH", USER, "Entry pushed to ng_core_banking");
        failures.checkpoint("CORE_PUSH");
        a.setStatus(LoanStatus.EXIT.name());
        apps.save(a);
        history.record(a, "EXIT", "CORE_BANKING_PUSH", "EXIT", USER, "Push confirmed; case exited");
        return true;
    }
}
