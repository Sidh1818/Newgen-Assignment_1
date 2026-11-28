package org.example.miniloanoriginationapplication.repository;

import org.example.miniloanoriginationapplication.entity.LoanApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LoanApplicationRepository extends JpaRepository<LoanApplication, Long> {

    /**
     * Row lock so two threads/users can never move the same application at the same time.
     * Native "FOR UPDATE" (not JPA's PESSIMISTIC_WRITE, which generates "FOR UPDATE OF alias" that MariaDB rejects),
     * so it works on both MariaDB and MySQL. Must be called inside a transaction.
     */
    @Query(value = "SELECT * FROM loan_applications WHERE application_id = :id FOR UPDATE", nativeQuery = true)
    Optional<LoanApplication> findForUpdate(@Param("id") Long id);

    Optional<LoanApplication> findByApplicationNumber(String applicationNumber);

    boolean existsByCustomerCustomerIdAndProductAndStatusIn(Long customerId, String product, Collection<String> statuses);

    @Query("select a.applicationId from LoanApplication a where a.status = :status order by a.applicationId")
    List<Long> findIdsByStatus(@Param("status") String status);

    @Query("select a from LoanApplication a join fetch a.customer where a.status = :status order by a.applicationId")
    List<LoanApplication> findWithCustomerByStatus(@Param("status") String status);
}