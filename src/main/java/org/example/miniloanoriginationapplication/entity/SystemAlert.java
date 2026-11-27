package org.example.miniloanoriginationapplication.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Unique (application_id, alert_type) is enforced by the database (uk_application_alert). */
@Entity
@Table(name = "system_alerts")
@Getter
@Setter
@NoArgsConstructor
public class SystemAlert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "alert_id")
    private Long alertId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    private LoanApplication application;

    @Column(name = "alert_type", nullable = false, length = 40)
    private String alertType;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
