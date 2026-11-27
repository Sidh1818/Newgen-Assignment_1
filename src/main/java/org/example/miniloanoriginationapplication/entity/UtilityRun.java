package org.example.miniloanoriginationapplication.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "utility_runs")
@Getter
@Setter
@NoArgsConstructor
public class UtilityRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "run_id")
    private Long runId;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "result", nullable = false, length = 20)
    private String result;

    @Column(name = "applications_processed")
    private Integer applicationsProcessed;

    @Column(name = "alerts_created")
    private Integer alertsCreated;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;
}
