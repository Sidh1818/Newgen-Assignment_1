package org.example.miniloanoriginationapplication.service;

import org.example.miniloanoriginationapplication.domain.IndianFormat;
import org.example.miniloanoriginationapplication.entity.Customer;
import org.example.miniloanoriginationapplication.entity.LoanApplication;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** Generates the Application Form document once Credit Approval is submitted (HTML, openable / printable as PDF). */
@Service
public class ApplicationFormService {
    private final Path dir;

    public ApplicationFormService(@Value("${loan.forms.dir:./forms}") String dir) {
        this.dir = Paths.get(dir);
    }

    public String generate(LoanApplication a) {
        Customer c = a.getCustomer();
        String html = "<!DOCTYPE html><html><head><meta charset=\"UTF-8\"><title>Application Form "
                + esc(a.getApplicationNumber()) + "</title><style>body{font-family:Arial;margin:40px}"
                + "table{border-collapse:collapse;width:600px}td,th{border:1px solid #999;padding:6px;text-align:left}"
                + "th{background:#eee;width:40%}</style></head><body>"
                + "<h1>Loan Application Form</h1><h3>" + esc(a.getApplicationNumber()) + "</h3>"
                + "<h2>Applicant</h2><table>"
                + row("Customer ID", String.valueOf(c.getCustomerId())) + row("Name", c.getName())
                + row("Date of birth", String.valueOf(c.getDateOfBirth())) + row("Mobile", c.getMobile())
                + row("Address", c.getAddress()) + row("KYC details", c.getKycDetails()) + "</table>"
                + "<h2>Loan</h2><table>"
                + row("Product", a.getProduct()) + row("Branch", a.getBranchCode() + " - " + a.getBranchName())
                + row("Requested amount (INR)", IndianFormat.amount(a.getRequestedAmount()))
                + row("Tenure (months)", String.valueOf(a.getTenureMonths()))
                + row("Annual interest rate (%)", String.valueOf(a.getAnnualInterestRate()))
                + row("EMI (INR)", IndianFormat.amount(a.getProposedEmi()))
                + row("Monthly net income (INR)", IndianFormat.amount(a.getMonthlyIncome()))
                + row("Existing obligations (INR)", IndianFormat.amount(a.getExistingMonthlyObligations()))
                + row("FOIR (%)", String.valueOf(a.getFoirPercentage())) + "</table>"
                + "<h2>Approval</h2><table>"
                + row("Approved amount (INR)", IndianFormat.amount(a.getApprovedAmount()))
                + row("Approved by (reviewer)", a.getReviewerCode())
                + row("Approval date", String.valueOf(a.getDecidedAt()))
                + row("Reviewer remarks", a.getDecisionReason()) + "</table></body></html>";
        try {
            Files.createDirectories(dir);
            Path file = dir.resolve("application_form_" + a.getApplicationNumber() + ".html");
            Files.writeString(file, html, StandardCharsets.UTF_8);
            return file.toAbsolutePath().toString();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not generate application form", e);
        }
    }

    private static String row(String k, String v) {
        return "<tr><th>" + esc(k) + "</th><td>" + esc(v) + "</td></tr>";
    }

    private static String esc(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
