package org.example.miniloanoriginationapplication.repository;

import org.example.miniloanoriginationapplication.entity.ApplicationHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ApplicationHistoryRepository extends JpaRepository<ApplicationHistory, Long> {
    List<ApplicationHistory> findByApplicationApplicationIdOrderByHistoryIdAsc(Long applicationId);
}
