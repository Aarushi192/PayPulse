-- PayPulse database schema. Run this whole file in MySQL Workbench (plain lightning bolt).
-- Needs MySQL 8.0.16 or newer (CHECK constraints are enforced from that version).
-- Edit only your own table section so merges stay clean.

CREATE DATABASE IF NOT EXISTS paypulse;
USE paypulse;

DROP TABLE IF EXISTS fraud_flags;
DROP TABLE IF EXISTS transactions;
DROP TABLE IF EXISTS users;

-- ===== Person A: users =====
CREATE TABLE users (
                       upi_id          VARCHAR(50)   NOT NULL,
                       name            VARCHAR(100)  NOT NULL,
                       pin_hash        VARCHAR(100)  NOT NULL,
                       balance         DECIMAL(12,2) NOT NULL DEFAULT 0.00,
                       failed_attempts INT           NOT NULL DEFAULT 0,
                       locked          BOOLEAN       NOT NULL DEFAULT FALSE,
                       daily_spent     DECIMAL(12,2) NOT NULL DEFAULT 0.00,
                       user_type       VARCHAR(20)   NOT NULL DEFAULT 'REGULAR',
                       PRIMARY KEY (upi_id),
                       CONSTRAINT chk_users_balance      CHECK (balance >= 0),
                       CONSTRAINT chk_users_daily_spent  CHECK (daily_spent >= 0),
                       CONSTRAINT chk_users_failed       CHECK (failed_attempts >= 0),
                       CONSTRAINT chk_users_type         CHECK (user_type IN ('REGULAR', 'MERCHANT'))
);

-- ===== Person B: transactions (replace with Person B's latest version) =====
CREATE TABLE transactions (
                              id           INT           NOT NULL AUTO_INCREMENT,
                              sender_upi   VARCHAR(50)   NOT NULL,
                              receiver_upi VARCHAR(50)   NOT NULL,
                              amount       DECIMAL(12,2) NOT NULL,
                              txn_type     VARCHAR(20)   NOT NULL DEFAULT 'P2P',
                              created_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
                              status       VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
                              PRIMARY KEY (id),
                              CONSTRAINT fk_txn_sender   FOREIGN KEY (sender_upi)   REFERENCES users (upi_id),
                              CONSTRAINT fk_txn_receiver FOREIGN KEY (receiver_upi) REFERENCES users (upi_id),
                              CONSTRAINT chk_txn_amount  CHECK (amount > 0)
);

-- ===== Person C: fraud_flags (replace with Person C's latest version) =====
CREATE TABLE fraud_flags (
                             id             INT          NOT NULL AUTO_INCREMENT,
                             transaction_id INT          NOT NULL,
                             reason         VARCHAR(200) NOT NULL,
                             risk_score     INT          NOT NULL,
                             flagged_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
                             PRIMARY KEY (id),
                             CONSTRAINT fk_flag_txn FOREIGN KEY (transaction_id) REFERENCES transactions (id)
);