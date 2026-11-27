package org.example.miniloanoriginationapplication.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "customers")
@Getter
@Setter
@NoArgsConstructor
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "customer_id")
    private Long customerId;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;

    @Column(name = "mobile", nullable = false, length = 10)
    private String mobile;

    @Column(name = "address", length = 500)
    private String address;

    @Column(name = "kyc_details", length = 500)
    private String kycDetails;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
