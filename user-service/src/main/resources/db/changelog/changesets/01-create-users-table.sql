--liquibase formatted sql

--changeset anbn:01-create-users-table
CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    first_name VARCHAR(50) NOT NULL,
    last_name VARCHAR(50) NOT NULL,
    passport VARCHAR(20) NOT NULL,
    monthly_income NUMERIC(15, 2) NOT NULL,
    account_balance NUMERIC(15, 2) NOT NULL DEFAULT 0.00,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_users_passport UNIQUE (passport)
);

CREATE INDEX idx_users_passport ON users(passport);
