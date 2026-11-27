-- Parameterised reports. Each block starts with "-- name: <KEY>". '?' are JDBC prepared-statement parameters.
-- An empty-string parameter means "no filter".

-- name: R1_APPLICATION_REGISTER
-- params: product ('' = all), status ('' = all)
SELECT a.application_number, c.name AS customer, a.product, a.requested_amount, a.proposed_emi,
       a.status, DATE(a.submitted_at) AS submission_date
FROM loan_applications a
JOIN customers c ON c.customer_id = a.customer_id
WHERE (? = '' OR a.product = ?)
  AND (? = '' OR a.status = ?)
ORDER BY a.application_id;

-- name: R2A_PIPELINE_PRODUCT_STATUS
SELECT a.product, a.status, COUNT(*) AS application_count, SUM(a.requested_amount) AS total_requested_amount
FROM loan_applications a
GROUP BY a.product, a.status
ORDER BY a.product, a.status;

-- name: R2B_PIPELINE_BRANCH_PRODUCT
SELECT a.branch_code, a.branch_name, a.product, COUNT(*) AS application_count,
       SUM(a.requested_amount) AS total_requested_amount
FROM loan_applications a
GROUP BY a.branch_code, a.branch_name, a.product
ORDER BY a.branch_code, a.product;

-- name: R3_DAILY
-- params: from (inclusive), to-exclusive (caller passes to+1 day), branch ('' = all)
SELECT DATE(d.disbursed_at) AS period, COUNT(*) AS disbursement_count, SUM(d.amount) AS total_amount
FROM disbursements d
JOIN loan_applications a ON a.application_id = d.application_id
WHERE d.disbursed_at >= ? AND d.disbursed_at < ? AND (? = '' OR a.branch_code = ?)
GROUP BY period
ORDER BY period;

-- name: R3_MONTHLY
SELECT DATE_FORMAT(d.disbursed_at, '%Y-%m') AS period, COUNT(*) AS disbursement_count, SUM(d.amount) AS total_amount
FROM disbursements d
JOIN loan_applications a ON a.application_id = d.application_id
WHERE d.disbursed_at >= ? AND d.disbursed_at < ? AND (? = '' OR a.branch_code = ?)
GROUP BY period
ORDER BY period;

-- name: R3_QUARTERLY
SELECT CONCAT(YEAR(d.disbursed_at), '-Q', QUARTER(d.disbursed_at)) AS period,
       COUNT(*) AS disbursement_count, SUM(d.amount) AS total_amount
FROM disbursements d
JOIN loan_applications a ON a.application_id = d.application_id
WHERE d.disbursed_at >= ? AND d.disbursed_at < ? AND (? = '' OR a.branch_code = ?)
GROUP BY period
ORDER BY period;

-- name: R3_BRANCHWISE
-- Branch-wise daily disbursements for the range
SELECT a.branch_code, a.branch_name, DATE(d.disbursed_at) AS period,
       COUNT(*) AS disbursement_count, SUM(d.amount) AS total_amount
FROM disbursements d
JOIN loan_applications a ON a.application_id = d.application_id
WHERE d.disbursed_at >= ? AND d.disbursed_at < ?
GROUP BY a.branch_code, a.branch_name, period
ORDER BY a.branch_code, period;

-- name: R4_OVERDUE_REVIEWS
-- params: business date, business date, overdue-days threshold
SELECT a.application_number, c.name AS customer, a.requested_amount,
       DATE(a.submitted_at) AS submitted_on, DATEDIFF(?, DATE(a.submitted_at)) AS days_waiting
FROM loan_applications a
JOIN customers c ON c.customer_id = a.customer_id
WHERE a.status = 'UNDER_REVIEW'
  AND DATEDIFF(?, DATE(a.submitted_at)) > ?
ORDER BY days_waiting DESC, a.application_id;

-- name: R5_CUSTOMERS_WITHOUT_DISBURSEMENT
SELECT c.customer_id, c.name, c.mobile
FROM customers c
WHERE EXISTS (SELECT 1 FROM loan_applications a WHERE a.customer_id = c.customer_id)
  AND NOT EXISTS (SELECT 1 FROM loan_applications a
                  JOIN disbursements d ON d.application_id = a.application_id
                  WHERE a.customer_id = c.customer_id)
ORDER BY c.customer_id;

-- name: R6_REPEAT_APPLICANTS
SELECT c.customer_id, c.name, COUNT(*) AS application_count, SUM(a.requested_amount) AS total_requested_amount
FROM customers c
JOIN loan_applications a ON a.customer_id = c.customer_id
GROUP BY c.customer_id, c.name
HAVING COUNT(*) > 1
ORDER BY application_count DESC, c.customer_id;
