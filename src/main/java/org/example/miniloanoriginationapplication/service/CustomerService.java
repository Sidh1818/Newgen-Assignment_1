package org.example.miniloanoriginationapplication.service;

import org.example.miniloanoriginationapplication.config.BusinessClock;
import org.example.miniloanoriginationapplication.domain.BusinessException;
import org.example.miniloanoriginationapplication.dto.CreateCustomerRequest;
import org.example.miniloanoriginationapplication.dto.CustomerDto;
import org.example.miniloanoriginationapplication.entity.Customer;
import org.example.miniloanoriginationapplication.repository.CustomerRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CustomerService {
    private final CustomerRepository repo;
    private final BusinessClock clock;

    public CustomerService(CustomerRepository repo, BusinessClock clock) {
        this.repo = repo;
        this.clock = clock;
    }

    @Transactional
    public CustomerDto create(CreateCustomerRequest r) {
        List<String> errors = new ArrayList<>();
        if (r.name() == null || r.name().isBlank()) {
            errors.add("Name is required");
        }
        if (r.dateOfBirth() == null) {
            errors.add("Date of birth is required");
        } else if (r.dateOfBirth().isAfter(clock.today())) {
            errors.add("Date of birth cannot be in the future");
        }
        String mobile = r.mobile() == null ? "" : r.mobile().trim();
        if (!mobile.matches("\\d{10}")) {
            errors.add("Mobile must contain exactly 10 digits");
        }
        if (!errors.isEmpty()) {
            throw new BusinessException("Invalid customer data", errors);
        }
        if (repo.existsByMobile(mobile)) {
            throw new BusinessException("Mobile number " + mobile + " is already registered to another customer");
        }
        Customer c = new Customer();
        c.setName(r.name().trim());
        c.setDateOfBirth(r.dateOfBirth());
        c.setMobile(mobile);
        c.setAddress(r.address());
        c.setKycDetails(r.kycDetails());
        c.setCreatedAt(clock.now());
        try {
            return CustomerDto.from(repo.saveAndFlush(c));
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException("Mobile number " + mobile + " is already registered to another customer");
        }
    }

    /** Search by customer id, name (partial) or mobile (partial). */
    @Transactional(readOnly = true)
    public List<CustomerDto> search(String q) {
        if (q == null || q.isBlank()) {
            return repo.findAll().stream().map(CustomerDto::from).toList();
        }
        String term = q.trim();
        Map<Long, Customer> found = new LinkedHashMap<>();
        if (term.matches("\\d{1,18}")) {
            repo.findById(Long.parseLong(term)).ifPresent(c -> found.put(c.getCustomerId(), c));
            repo.findByMobileContaining(term).forEach(c -> found.put(c.getCustomerId(), c));
        }
        repo.findByNameContainingIgnoreCase(term).forEach(c -> found.put(c.getCustomerId(), c));
        return found.values().stream().map(CustomerDto::from).toList();
    }
}
