package org.example.miniloanoriginationapplication.domain;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Application life-cycle and the ONLY allowed transitions.
 * APPROVED is the "CREDIT APPROVAL" stage, DISBURSED is the "DISBURSEMENT" stage.
 * CORE_BANKING_PUSH and EXIT are system stages driven by the CoreDataPush utility.
 */
public enum LoanStatus {
    DRAFT, UNDER_REVIEW, APPROVED, REJECTED, DISBURSED, CORE_BANKING_PUSH, EXIT;

    private static final Map<LoanStatus, Set<LoanStatus>> ALLOWED = new EnumMap<>(LoanStatus.class);

    static {
        ALLOWED.put(DRAFT, EnumSet.of(UNDER_REVIEW, REJECTED));
        ALLOWED.put(UNDER_REVIEW, EnumSet.of(APPROVED, REJECTED));
        ALLOWED.put(APPROVED, EnumSet.of(DISBURSED, REJECTED));   // credit approval stage can still reject
        ALLOWED.put(REJECTED, EnumSet.noneOf(LoanStatus.class));  // terminal
        ALLOWED.put(DISBURSED, EnumSet.of(CORE_BANKING_PUSH));    // system only
        ALLOWED.put(CORE_BANKING_PUSH, EnumSet.of(EXIT));         // system only
        ALLOWED.put(EXIT, EnumSet.noneOf(LoanStatus.class));      // terminal
    }

    public boolean canMoveTo(LoanStatus target) {
        return ALLOWED.get(this).contains(target);
    }

    /** DRAFT, UNDER_REVIEW and APPROVED block another application for the same customer and product. */
    public boolean isActive() {
        return this == DRAFT || this == UNDER_REVIEW || this == APPROVED;
    }

    public String stage() {
        return switch (this) {
            case APPROVED -> "CREDIT APPROVAL";
            case DISBURSED -> "DISBURSEMENT";
            default -> name();
        };
    }

    public static LoanStatus parse(String s) {
        return valueOf(s);
    }

    public static void assertTransition(LoanStatus from, LoanStatus to) {
        if (!from.canMoveTo(to)) {
            throw new BusinessException("Invalid status transition: " + from + " -> " + to);
        }
    }
}
