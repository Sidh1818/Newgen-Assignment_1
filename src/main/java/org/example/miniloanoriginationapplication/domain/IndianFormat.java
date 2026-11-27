package org.example.miniloanoriginationapplication.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Formats amounts as ##,##,###,###.## (Indian digit grouping), always 2 decimals. */
public final class IndianFormat {
    private IndianFormat() {
    }

    public static String amount(BigDecimal value) {
        if (value == null) {
            return "";
        }
        BigDecimal v = value.setScale(2, RoundingMode.HALF_UP);
        boolean negative = v.signum() < 0;
        String plain = v.abs().toPlainString();
        int dot = plain.indexOf('.');
        String integer = plain.substring(0, dot);
        String fraction = plain.substring(dot);
        String grouped;
        if (integer.length() <= 3) {
            grouped = integer;
        } else {
            String last3 = integer.substring(integer.length() - 3);
            String rest = integer.substring(0, integer.length() - 3);
            StringBuilder sb = new StringBuilder();
            int first = rest.length() % 2;
            if (first > 0) {
                sb.append(rest, 0, first);
            }
            for (int i = first; i < rest.length(); i += 2) {
                if (sb.length() > 0) {
                    sb.append(',');
                }
                sb.append(rest, i, i + 2);
            }
            grouped = sb + "," + last3;
        }
        return (negative ? "-" : "") + grouped + fraction;
    }
}
