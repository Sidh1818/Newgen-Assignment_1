package org.example.miniloanoriginationapplication.dto;

import org.example.miniloanoriginationapplication.entity.ApplicationHistory;

import java.time.LocalDateTime;

public record HistoryDto(Long historyId, String action, String oldStatus, String newStatus,
                         String performedBy, LocalDateTime performedAt, String remarks) {
    public static HistoryDto from(ApplicationHistory h) {
        return new HistoryDto(h.getHistoryId(), h.getAction(), h.getOldStatus(), h.getNewStatus(),
                h.getPerformedBy(), h.getPerformedAt(), h.getRemarks());
    }
}
