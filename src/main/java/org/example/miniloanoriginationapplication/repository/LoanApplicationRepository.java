package org.example.miniloanoriginationapplication.repository;

import jakarta.persistence.LockModeType;
import org.example.miniloanoriginationapplication.entity.LoanApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LoanApplicationRepository extends JpaRepository<LoanApplication, Long> {

    /** Row lock so two threads/users can never move the same application at the same time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from LoanApplication a where a.applicationId = :id")
    Optional<LoanApplication> findForUpdate(@Param("id") Long id);

    Optional<LoanApplication> findByApplicationNumber(String applicationNumber);

    boolean existsByCustomerCustomerIdAndProductAndStatusIn(Long customerId, String product, Collection<String> statuses);

    @Query("select a.applicationId from LoanApplication a where a.status = :status order by a.applicationId")
    List<Long> findIdsByStatus(@Param("status") String status);

    @Query("select a from LoanApplication a join fetch a.customer where a.status = :status order by a.applicationId")
    List<LoanApplication> findWithCustomerByStatus(@Param("status") String status);
}
