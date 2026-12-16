-- Only for a database that was created BEFORE the freeze / review features.
-- (The Java app also adds these columns by itself the first time it connects, so this file is optional.)
-- A fresh install does not need it: sql/schema.sql already has the columns.
-- Run once. "Duplicate column name" means that column already exists, which is fine.
USE paypulse;

ALTER TABLE users       ADD COLUMN frozen        BOOLEAN      NOT NULL DEFAULT FALSE;
ALTER TABLE users       ADD COLUMN frozen_reason VARCHAR(255) NOT NULL DEFAULT '';

ALTER TABLE fraud_flags ADD COLUMN review_status VARCHAR(20)  NOT NULL DEFAULT 'PENDING';
ALTER TABLE fraud_flags ADD COLUMN review_note   VARCHAR(255) NOT NULL DEFAULT '';
ALTER TABLE fraud_flags ADD COLUMN reviewed_at   DATETIME     NULL;
