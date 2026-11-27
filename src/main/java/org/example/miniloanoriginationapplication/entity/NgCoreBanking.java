package org.example.miniloanoriginationapplication.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Simulated core banking table. application_id is UNIQUE: the database itself prevents duplicate pushes. */
@Entity
@Table(name = "ng_core_banking")
@Getter
@Setter
@NoArgsConstructor
public class NgCoreBanking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    @Column(name = "customer_name", nullable = false, length = 100)
    private String customerName;

    @Column(name = "address", length = 500)
    private String address;

    @Column(name = "dob", nullable = false)
    private LocalDate dob;

    @Column(name = "kyc_details", length = 500)
    private String kycDetails;

    @Column(name = "approved_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal approvedAmount;

    @Column(name = "disbursed_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal disbursedAmount;

    @Column(name = "disbursed_date", nullable = false)
    private LocalDate disbursedDate;

    @Column(name = "pushed_at", nullable = false)
    private LocalDateTime pushedAt;
}
