package org.example.miniloanoriginationapplication.repository;

import org.example.miniloanoriginationapplication.entity.SystemAlert;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SystemAlertRepository extends JpaRepository<SystemAlert, Long> {
    boolean existsByApplicationApplicationIdAndAlertType(Long applicationId, String alertType);

    long countByAlertType(String alertType);
}
