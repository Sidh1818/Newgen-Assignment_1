package org.example.miniloanoriginationapplication.repository;

import org.example.miniloanoriginationapplication.entity.Disbursement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DisbursementRepository extends JpaRepository<Disbursement, Long> {
    boolean existsByApplicationApplicationId(Long applicationId);

    boolean existsByReference(String reference);

    Optional<Disbursement> findByApplicationApplicationId(Long applicationId);
}
