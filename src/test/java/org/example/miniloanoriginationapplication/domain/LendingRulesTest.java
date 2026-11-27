package org.example.miniloanoriginationapplication.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/** Pure-logic tests (no database): EMI/FOIR, boundaries, ages, state machine, ageing, formatting. */
class LendingRulesTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 27);
    private static final ProductRule PERSONAL = new ProductRule("PERSONAL", bd("50000"), bd("500000"), 12, 60, bd("20000"), bd("12"), true);
    private static final ProductRule EDUCATION = new ProductRule("EDUCATION", bd("100000"), bd("1000000"), 12, 84, bd("15000"), bd("10"), false);
    private static final Policy POLICY = Policy.defaults();

    private static BigDecimal bd(String s) {
        return new BigDecimal(s);
    }

    private static EligibilityEngine.Assessment personal(LocalDate dob, String amount, int tenure, String income, String obligations) {
        return EligibilityEngine.evaluate(new EligibilityEngine.Input(dob, "9876543210", bd(amount), tenure,
                bd(income), bd(obligations), false), PERSONAL, POLICY, TODAY);
    }

    private static final LocalDate DOB_OK = LocalDate.of(1995, 1, 1);

    @Test
    void workedEmiExample() {
        assertEquals(bd("8884.88"), EmiCalculator.emi(bd("100000"), bd("12"), 12));
    }

    @Test
    void workedFoirExamples() {
        var a = personal(DOB_OK, "100000", 12, "30000", "5000");
        assertEquals(bd("46.28"), a.foir());
        assertTrue(a.eligible());
        var b = personal(DOB_OK, "100000", 12, "30000", "7000");
        assertEquals(bd("52.95"), b.foir());
        assertFalse(b.eligible());
    }

    @Test
    void foirExactlyFiftyPassesAndJustAboveFails() {
        var exact = personal(DOB_OK, "100000", 12, "30000", "6115.12");   // (6115.12 + 8884.88) / 30000 = 50%
        assertEquals(bd("50.00"), exact.foir());
        assertTrue(exact.eligible());
        assertFalse(personal(DOB_OK, "100000", 12, "30000", "6115.13").eligible());
    }

    @Test
    void ageBoundaries() {
        assertFalse(personal(LocalDate.of(2006, 11, 27), "100000", 12, "90000", "0").eligible()); // 20
        assertTrue(personal(LocalDate.of(2005, 11, 27), "100000", 12, "90000", "0").eligible());  // 21
        assertTrue(personal(LocalDate.of(1966, 11, 27), "100000", 12, "90000", "0").eligible());  // 60
        assertFalse(personal(LocalDate.of(1965, 11, 27), "100000", 12, "90000", "0").eligible()); // 61
        assertFalse(personal(TODAY.plusDays(1), "100000", 12, "90000", "0").eligible());          // future DOB
    }

    @Test
    void personalBoundariesAreInclusive() {
        assertFalse(personal(DOB_OK, "49999.99", 12, "90000", "0").eligible());
        assertTrue(personal(DOB_OK, "50000", 12, "90000", "0").eligible());
        assertTrue(personal(DOB_OK, "500000", 60, "900000", "0").eligible());
        assertFalse(personal(DOB_OK, "500000.01", 60, "900000", "0").eligible());
        assertFalse(personal(DOB_OK, "100000", 11, "90000", "0").eligible());
        assertTrue(personal(DOB_OK, "100000", 12, "90000", "0").eligible());
        assertTrue(personal(DOB_OK, "100000", 60, "90000", "0").eligible());
        assertFalse(personal(DOB_OK, "100000", 61, "90000", "0").eligible());
        assertFalse(personal(DOB_OK, "50000", 12, "19999.99", "0").eligible());
        assertTrue(personal(DOB_OK, "50000", 12, "20000", "0").eligible());
    }

    @Test
    void educationBoundariesAndNoCoBorrower() {
        var ok = EligibilityEngine.evaluate(new EligibilityEngine.Input(DOB_OK, "9876543210", bd("1000000"), 84,
                bd("100000"), bd("0"), false), EDUCATION, POLICY, TODAY);
        assertTrue(ok.eligible());
        var tooLong = EligibilityEngine.evaluate(new EligibilityEngine.Input(DOB_OK, "9876543210", bd("1000000"), 85,
                bd("100000"), bd("0"), false), EDUCATION, POLICY, TODAY);
        assertFalse(tooLong.eligible());
        var co = EligibilityEngine.evaluate(new EligibilityEngine.Input(DOB_OK, "9876543210", bd("100000"), 12,
                bd("100000"), bd("0"), true), EDUCATION, POLICY, TODAY);
        assertFalse(co.eligible());
    }

    @Test
    void allFailedRulesAreReported() {
        var r = EligibilityEngine.evaluate(new EligibilityEngine.Input(LocalDate.of(2010, 1, 1), "123", bd("1000"), 5,
                bd("1000"), bd("500"), false), PERSONAL, POLICY, TODAY);
        assertFalse(r.eligible());
        assertTrue(r.failedRules().size() >= 5, "expected every violated rule, got " + r.failedRules());
    }

    @Test
    void stateMachine() {
        assertTrue(LoanStatus.DRAFT.canMoveTo(LoanStatus.UNDER_REVIEW));
        assertTrue(LoanStatus.DRAFT.canMoveTo(LoanStatus.REJECTED));
        assertTrue(LoanStatus.UNDER_REVIEW.canMoveTo(LoanStatus.APPROVED));
        assertTrue(LoanStatus.APPROVED.canMoveTo(LoanStatus.DISBURSED));
        assertFalse(LoanStatus.DRAFT.canMoveTo(LoanStatus.APPROVED));
        assertFalse(LoanStatus.UNDER_REVIEW.canMoveTo(LoanStatus.DISBURSED));
        assertFalse(LoanStatus.DISBURSED.canMoveTo(LoanStatus.APPROVED));
        for (LoanStatus s : LoanStatus.values()) {
            assertFalse(LoanStatus.REJECTED.canMoveTo(s), "REJECTED is terminal");
        }
        assertThrows(BusinessException.class, () -> LoanStatus.assertTransition(LoanStatus.REJECTED, LoanStatus.DRAFT));
    }

    @Test
    void activeStatuses() {
        assertTrue(LoanStatus.DRAFT.isActive());
        assertTrue(LoanStatus.UNDER_REVIEW.isActive());
        assertTrue(LoanStatus.APPROVED.isActive());
        assertFalse(LoanStatus.REJECTED.isActive());
        assertFalse(LoanStatus.DISBURSED.isActive());
    }

    @Test
    void reviewAgeing() {
        LocalDate submitted = LocalDate.of(2026, 10, 23);
        assertFalse(ReviewAgeing.isOverdue(submitted, LocalDate.of(2026, 10, 25), 2)); // 2 days
        assertTrue(ReviewAgeing.isOverdue(submitted, LocalDate.of(2026, 10, 26), 2));  // 3 days
    }

    @Test
    void indianFormat() {
        assertEquals("1,00,000.00", IndianFormat.amount(bd("100000")));
        assertEquals("12,34,56,789.50", IndianFormat.amount(bd("123456789.5")));
        assertEquals("999.00", IndianFormat.amount(bd("999")));
        assertEquals("1,000.00", IndianFormat.amount(bd("1000")));
    }
}
