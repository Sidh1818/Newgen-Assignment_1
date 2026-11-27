package org.example.miniloanoriginationapplication.dto;

import java.time.LocalDate;

public record CreateCustomerRequest(String name, LocalDate dateOfBirth, String mobile,
                                    String address, String kycDetails) {
}
