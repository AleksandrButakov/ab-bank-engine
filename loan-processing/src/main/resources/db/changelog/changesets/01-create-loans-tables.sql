--liquibase formatted sql

--changeset anbn:01-create-loans-tables
CREATE TABLE loans (
    id BIGSERIAL PRIMARY KEY,
    application_id UUID NOT NULL UNIQUE,
    user_id BIGINT NOT NULL,
    principal_amount NUMERIC(15, 2) NOT NULL,
    accrued_interest NUMERIC(15, 2) NOT NULL DEFAULT 0.00,
    interest_rate NUMERIC(5, 2) NOT NULL,
    term_months INT NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE loan_payment_schedule (
    id BIGSERIAL PRIMARY KEY,
    loan_id BIGINT NOT NULL,
    payment_number INT NOT NULL,
    payment_date DATE NOT NULL,
    principal_part NUMERIC(15, 2) NOT NULL,
    interest_part NUMERIC(15, 2) NOT NULL,
    is_paid BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_schedule_loan FOREIGN KEY (loan_id) REFERENCES loans(id) ON DELETE CASCADE
);

CREATE INDEX idx_loans_status ON loans(status) WHERE status = 'ACTIVE';
CREATE INDEX idx_schedule_loan_id ON loan_payment_schedule(loan_id);
