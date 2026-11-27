package org.example.miniloanoriginationapplication.dto;

import java.time.LocalDateTime;

public record UtilityRunDto(Long runId, LocalDateTime startedAt, LocalDateTime completedAt, String result,
                            Integer applicationsProcessed, Integer alertsCreated, String errorMessage,
                            String csvFile) {
}
