-- Mini Loan Origination - MySQL 8.0.16+ schema (idempotent: safe to run on every start)
-- Seven tables: the six logical tables plus ng_core_banking (simulated core banking).

CREATE TABLE IF NOT EXISTS customers (
    customer_id   BIGINT       NOT NULL AUTO_INCREMENT,
    name          VARCHAR(100) NOT NULL,
    date_of_birth DATE         NOT NULL,
    mobile        VARCHAR(10)  NOT NULL,
    address       VARCHAR(500) NULL,
    kyc_details   VARCHAR(500) NULL,
    created_at    DATETIME     NOT NULL,
    PRIMARY KEY (customer_id),
    CONSTRAINT uq_customer_mobile UNIQUE (mobile),
    CONSTRAINT ck_customer_mobile CHECK (mobile REGEXP '^[0-9]{10}$')
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS loan_applications (
    application_id               BIGINT        NOT NULL AUTO_INCREMENT,
    application_number           VARCHAR(50)   NOT NULL,
    customer_id                  BIGINT        NOT NULL,
    product                      VARCHAR(20)   NOT NULL,
    branch_code                  VARCHAR(20)   NOT NULL,
    branch_name                  VARCHAR(100)  NOT NULL,
    requested_amount             DECIMAL(15,2) NOT NULL,
    tenure_months                INT           NOT NULL,
    monthly_income               DECIMAL(15,2) NOT NULL,
    existing_monthly_obligations DECIMAL(15,2) NOT NULL DEFAULT 0,
    co_borrower                  TINYINT(1)    NOT NULL DEFAULT 0,
    annual_interest_rate         DECIMAL(5,2)  NULL,
    proposed_emi                 DECIMAL(15,2) NULL,
    foir_percentage              DECIMAL(10,2) NULL,
    eligible                     TINYINT(1)    NULL,
    eligibility_reasons          TEXT          NULL,
    status                       VARCHAR(30)   NOT NULL,
    created_at                   DATETIME      NOT NULL,
    submitted_at                 DATETIME      NULL,
    decided_at                   DATETIME      NULL,
    reviewer_code                VARCHAR(30)   NULL,
    decision_reason              TEXT          NULL,
    approved_amount              DECIMAL(15,2) NULL,
    credit_approved_at           DATETIME      NULL,
    application_form_path        VARCHAR(500)  NULL,
    -- Non-NULL only while the application is active. UNIQUE on it = "one active application per customer per product"
    -- enforced by the database itself (MySQL has no partial unique index).
    active_key VARCHAR(60) GENERATED ALWAYS AS (
        CASE WHEN status IN ('DRAFT', 'UNDER_REVIEW', 'APPROVED')
             THEN CONCAT(customer_id, '-', product) ELSE NULL END) STORED,
    PRIMARY KEY (application_id),
    CONSTRAINT uq_application_number UNIQUE (application_number),
    CONSTRAINT uq_one_active_per_product UNIQUE (active_key),
    CONSTRAINT fk_app_customer FOREIGN KEY (customer_id) REFERENCES customers (customer_id),
    CONSTRAINT ck_app_product CHECK (product IN ('PERSONAL', 'EDUCATION')),
    CONSTRAINT ck_app_status CHECK (status IN ('DRAFT', 'UNDER_REVIEW', 'APPROVED', 'REJECTED',
                                               'DISBURSED', 'CORE_BANKING_PUSH', 'EXIT')),
    CONSTRAINT ck_app_amount CHECK (requested_amount > 0),
    CONSTRAINT ck_app_tenure CHECK (tenure_months > 0),
    CONSTRAINT ck_app_income CHECK (monthly_income > 0),
    CONSTRAINT ck_app_obligations CHECK (existing_monthly_obligations >= 0),
    INDEX idx_app_status (status),
    INDEX idx_app_customer (customer_id)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS disbursements (
    disbursement_id BIGINT        NOT NULL AUTO_INCREMENT,
    application_id  BIGINT        NOT NULL,
    reference       VARCHAR(50)   NOT NULL,
    amount          DECIMAL(15,2) NOT NULL,
    disbursed_at    DATETIME      NOT NULL,
    PRIMARY KEY (disbursement_id),
    CONSTRAINT uq_disb_application UNIQUE (application_id),   -- one disbursement per application
    CONSTRAINT uq_disb_reference UNIQUE (reference),          -- globally unique reference
    CONSTRAINT fk_disb_application FOREIGN KEY (application_id) REFERENCES loan_applications (application_id),
    CONSTRAINT ck_disb_amount CHECK (amount > 0)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS application_history (
    history_id     BIGINT      NOT NULL AUTO_INCREMENT,
    application_id BIGINT      NOT NULL,
    action         VARCHAR(40) NOT NULL,
    old_status     VARCHAR(30) NULL,
    new_status     VARCHAR(30) NULL,
    performed_by   VARCHAR(30) NOT NULL,
    performed_at   DATETIME    NOT NULL,
    remarks        TEXT        NULL,
    PRIMARY KEY (history_id),
    CONSTRAINT fk_hist_application FOREIGN KEY (application_id) REFERENCES loan_applications (application_id),
    INDEX idx_hist_application (application_id)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS system_alerts (
    alert_id       BIGINT      NOT NULL AUTO_INCREMENT,
    application_id BIGINT      NOT NULL,
    alert_type     VARCHAR(40) NOT NULL,
    created_at     DATETIME    NOT NULL,
    PRIMARY KEY (alert_id),
    CONSTRAINT uk_application_alert UNIQUE (application_id, alert_type),  -- no duplicate alerts
    CONSTRAINT fk_alert_application FOREIGN KEY (application_id) REFERENCES loan_applications (application_id)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS utility_runs (
    run_id                BIGINT      NOT NULL AUTO_INCREMENT,
    started_at            DATETIME    NOT NULL,
    completed_at          DATETIME    NULL,
    result                VARCHAR(20) NOT NULL,
    applications_processed INT        NULL,
    alerts_created        INT         NULL,
    error_message         TEXT        NULL,
    PRIMARY KEY (run_id)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS ng_core_banking (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    customer_id      BIGINT        NOT NULL,
    application_id   BIGINT        NOT NULL,
    customer_name    VARCHAR(100)  NOT NULL,
    address          VARCHAR(500)  NULL,
    dob              DATE          NOT NULL,
    kyc_details      VARCHAR(500)  NULL,
    approved_amount  DECIMAL(15,2) NOT NULL,
    disbursed_amount DECIMAL(15,2) NOT NULL,
    disbursed_date   DATE          NOT NULL,
    pushed_at        DATETIME      NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_core_application UNIQUE (application_id),   -- no duplicate push, enforced by DB
    CONSTRAINT fk_core_application FOREIGN KEY (application_id) REFERENCES loan_applications (application_id),
    CONSTRAINT fk_core_customer FOREIGN KEY (customer_id) REFERENCES customers (customer_id)
) ENGINE = InnoDB;
