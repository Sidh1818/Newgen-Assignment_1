package org.example.miniloanoriginationapplication.service;

import org.example.miniloanoriginationapplication.config.BusinessClock;
import org.example.miniloanoriginationapplication.entity.ApplicationHistory;
import org.example.miniloanoriginationapplication.entity.LoanApplication;
import org.example.miniloanoriginationapplication.repository.ApplicationHistoryRepository;
import org.springframework.stereotype.Component;

/** Writes the audit row. Always called inside the caller's transaction. */
@Component
public class HistoryRecorder {
    private final ApplicationHistoryRepository repo;
    private final BusinessClock clock;

    public HistoryRecorder(ApplicationHistoryRepository repo, BusinessClock clock) {
        this.repo = repo;
        this.clock = clock;
    }

    public void record(LoanApplication app, String action, String oldStatus, String newStatus,
                       String user, String remarks) {
        ApplicationHistory h = new ApplicationHistory();
        h.setApplication(app);
        h.setAction(action);
        h.setOldStatus(oldStatus);
        h.setNewStatus(newStatus);
        h.setPerformedBy(user == null || user.isBlank() ? "SYSTEM" : user.trim());
        h.setPerformedAt(clock.now());
        h.setRemarks(remarks);
        repo.save(h);
    }
}
