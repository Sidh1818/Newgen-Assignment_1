package org.example.miniloanoriginationapplication.repository;

import org.example.miniloanoriginationapplication.entity.NgCoreBanking;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NgCoreBankingRepository extends JpaRepository<NgCoreBanking, Long> {
    boolean existsByApplicationId(Long applicationId);
}
