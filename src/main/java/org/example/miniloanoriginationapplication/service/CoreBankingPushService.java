package org.example.miniloanoriginationapplication.service;

import org.example.miniloanoriginationapplication.repository.LoanApplicationRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import java.util.logging.Logger;

/** CoreDataPush utility logic: finds every DISBURSED case and pushes each one in its own transaction. */
@Service
public class CoreBankingPushService {
    private static final Logger LOG = Logger.getLogger(CoreBankingPushService.class.getName());

    private final LoanApplicationRepository apps;
    private final CoreBankingPushWorker worker;
    private final ReentrantLock running = new ReentrantLock();

    public CoreBankingPushService(LoanApplicationRepository apps, CoreBankingPushWorker worker) {
        this.apps = apps;
        this.worker = worker;
    }

    /** @return number of cases pushed in this cycle */
    public int pushPending() {
        if (!running.tryLock()) {
            return 0;                               // a cycle is already running
        }
        try {
            List<Long> ids = apps.findIdsByStatus("DISBURSED");
            int pushed = 0;
            for (Long id : ids) {
                try {
                    if (worker.pushOne(id)) {
                        pushed++;
                    }
                } catch (Exception e) {              // one bad case must not block the others
                    LOG.log(Level.WARNING, "Core push failed for application " + id + ": " + e.getMessage());
                }
            }
            return pushed;
        } finally {
            running.unlock();
        }
    }
}
