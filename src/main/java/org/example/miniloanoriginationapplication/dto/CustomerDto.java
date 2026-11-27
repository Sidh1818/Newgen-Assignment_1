package org.example.miniloanoriginationapplication.dto;

import org.example.miniloanoriginationapplication.entity.Customer;

import java.time.LocalDate;

public record CustomerDto(Long customerId, String name, LocalDate dateOfBirth, String mobile,
                          String address, String kycDetails) {
    public static CustomerDto from(Customer c) {
        return new CustomerDto(c.getCustomerId(), c.getName(), c.getDateOfBirth(), c.getMobile(),
                c.getAddress(), c.getKycDetails());
    }
}
