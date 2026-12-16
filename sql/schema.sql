-- ============================================================================
-- PayPulse database schema (all three modules)
--   users          Person A  accounts, balances, PIN, daily limit
--   transactions   Person B  every payment (P2P and bill), successful or failed
--   fraud_flags    Person C  alerts raised for a transaction
--
-- Run once:   mysql -u root -p < sql/schema.sql
-- Safe to run again: every table uses IF NOT EXISTS.
-- Order matters: transactions needs users, and fraud_flags needs transactions.
-- ============================================================================

CREATE DATABASE IF NOT EXISTS paypulse;
USE paypulse;

-- ---------------------------------------------------------------- users (A)
CREATE TABLE IF NOT EXISTS users (
                                     upi_id          VARCHAR(50)   PRIMARY KEY,                  -- e.g. ravi@upi
    name            VARCHAR(100)  NOT NULL,
    pin_hash        VARCHAR(255)  NOT NULL,
    balance         DECIMAL(12,2) NOT NULL DEFAULT 0,
    failed_attempts INT           NOT NULL DEFAULT 0,           -- wrong PINs in a row
    locked          BOOLEAN       NOT NULL DEFAULT FALSE,       -- true after 3 wrong PINs
    daily_spent     DECIMAL(12,2) NOT NULL DEFAULT 0,           -- reset every day
    user_type       VARCHAR(10)   NOT NULL DEFAULT 'REGULAR',   -- REGULAR or MERCHANT
    frozen          BOOLEAN       NOT NULL DEFAULT FALSE,       -- true when the admin froze the account (payments refused)
    frozen_reason   VARCHAR(255)  NOT NULL DEFAULT ''           -- why the admin froze it
    );

-- ---------------------------------------------------------- transactions (B)
CREATE TABLE IF NOT EXISTS transactions (
                                            id            INT           PRIMARY KEY,                    -- payment ID created in Java
                                            sender_upi    VARCHAR(50)   NOT NULL,
    receiver_upi  VARCHAR(50)   NOT NULL,
    amount        DECIMAL(12,2) NOT NULL,
    fee           DECIMAL(12,2) NOT NULL DEFAULT 0,             -- 0 for P2P, 1% (max 20) for BILL
    note          VARCHAR(255)  NOT NULL DEFAULT '',
    txn_type      VARCHAR(10)   NOT NULL,                       -- P2P or BILL
    status        VARCHAR(10)   NOT NULL,                       -- PENDING, SUCCESS or FAILED
    created_at    DATETIME      NOT NULL,
    FOREIGN KEY (sender_upi)   REFERENCES users(upi_id),
    FOREIGN KEY (receiver_upi) REFERENCES users(upi_id)
    );

-- -------------------------------------------------------------- fraud_flags (C)
CREATE TABLE IF NOT EXISTS fraud_flags (
                                           id              INT          AUTO_INCREMENT PRIMARY KEY,
                                           transaction_id  INT          NOT NULL,
                                           reason          VARCHAR(255) NOT NULL,
    risk_score      INT          NOT NULL,
    flagged_at      DATETIME     NOT NULL,
    review_status   VARCHAR(20)  NOT NULL DEFAULT 'PENDING',   -- PENDING, CONFIRMED_FRAUD or FALSE_ALARM (Java enum ReviewStatus)
    review_note     VARCHAR(255) NOT NULL DEFAULT '',          -- the admin's note
    reviewed_at     DATETIME     NULL,                         -- when the admin decided
    FOREIGN KEY (transaction_id) REFERENCES transactions(id)
    );

-- ------------------------------------------------------------ savings (B)
-- The savings wallet: money that is still the user's, but cannot be spent until moved back.
-- The app also creates this table by itself if it is missing.
CREATE TABLE IF NOT EXISTS savings (
                                       upi_id  VARCHAR(50)   PRIMARY KEY,
    amount  DECIMAL(12,2) NOT NULL DEFAULT 0,
    FOREIGN KEY (upi_id) REFERENCES users(upi_id)
    );
-- Savings moves are stored in transactions with txn_type SAVE (balance -> savings) or UNSAVE (savings -> balance).
