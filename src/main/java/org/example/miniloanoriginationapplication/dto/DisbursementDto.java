package org.example.miniloanoriginationapplication.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record DisbursementDto(String applicationNumber, Long customerId, String customerName,
                              BigDecimal amount, String reference, LocalDateTime disbursedAt) {
}
