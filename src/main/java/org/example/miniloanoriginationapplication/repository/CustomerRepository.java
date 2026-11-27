package org.example.miniloanoriginationapplication.repository;

import org.example.miniloanoriginationapplication.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
    boolean existsByMobile(String mobile);

    List<Customer> findByMobileContaining(String mobile);

    List<Customer> findByNameContainingIgnoreCase(String name);
}
