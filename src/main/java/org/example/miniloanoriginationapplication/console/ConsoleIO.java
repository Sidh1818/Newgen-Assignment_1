package org.example.miniloanoriginationapplication.console;

import org.example.miniloanoriginationapplication.domain.IndianFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Scanner;

/** Small console helper: validated prompts and table printing. */
final class ConsoleIO {
    private final Scanner in = new Scanner(System.in);

    String ask(String prompt) {
        System.out.print(prompt + ": ");
        return in.nextLine().trim();      // NoSuchElementException at EOF ends the menu loop
    }

    String ask(String prompt, String defaultValue) {
        String v = ask(prompt + " [" + defaultValue + "]");
        return v.isEmpty() ? defaultValue : v;
    }

    BigDecimal askDecimal(String prompt) {
        while (true) {
            String v = ask(prompt);
            try {
                return new BigDecimal(v.replace(",", ""));
            } catch (NumberFormatException e) {
                System.out.println("  Please enter a number.");
            }
        }
    }

    /** Tenure must be a whole number. */
    Integer askWholeNumber(String prompt) {
        while (true) {
            String v = ask(prompt);
            try {
                return Integer.valueOf(v);
            } catch (NumberFormatException e) {
                System.out.println("  Please enter a whole number.");
            }
        }
    }

    LocalDate askDate(String prompt) {
        while (true) {
            String v = ask(prompt + " (yyyy-MM-dd)");
            try {
                return LocalDate.parse(v);
            } catch (Exception e) {
                System.out.println("  Invalid date.");
            }
        }
    }

    boolean confirm(String prompt) {
        return ask(prompt + " (y/n)").equalsIgnoreCase("y");
    }

    void table(List<Map<String, Object>> rows) {
        if (rows.isEmpty()) {
            System.out.println("  (no rows)");
            return;
        }
        List<String> cols = new ArrayList<>(rows.get(0).keySet());
        int[] w = new int[cols.size()];
        List<String[]> cells = new ArrayList<>();
        for (int i = 0; i < cols.size(); i++) {
            w[i] = cols.get(i).length();
        }
        for (Map<String, Object> r : rows) {
            String[] line = new String[cols.size()];
            for (int i = 0; i < cols.size(); i++) {
                Object v = r.get(cols.get(i));
                line[i] = v == null ? "" : v instanceof BigDecimal bd ? IndianFormat.amount(bd) : String.valueOf(v);
                w[i] = Math.max(w[i], line[i].length());
            }
            cells.add(line);
        }
        StringBuilder head = new StringBuilder();
        for (int i = 0; i < cols.size(); i++) {
            head.append(String.format("%-" + w[i] + "s  ", cols.get(i)));
        }
        System.out.println(head);
        System.out.println("-".repeat(head.length()));
        for (String[] line : cells) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < line.length; i++) {
                sb.append(String.format("%-" + w[i] + "s  ", line[i]));
            }
            System.out.println(sb);
        }
        System.out.println(rows.size() + " row(s)");
    }

    static boolean isEof(Throwable t) {
        return t instanceof NoSuchElementException;
    }
}
