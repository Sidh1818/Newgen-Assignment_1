package org.example.miniloanoriginationapplication.repository;

import org.example.miniloanoriginationapplication.entity.UtilityRun;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UtilityRunRepository extends JpaRepository<UtilityRun, Long> {
    List<UtilityRun> findTop10ByOrderByRunIdDesc();
}
