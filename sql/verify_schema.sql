-- Run after schema.sql and seed.sql to check that the three tables fit together.
USE paypulse;

-- 1. All three tables exist
SHOW TABLES;

-- 2. Every foreign key and where it points (expect: sender_upi and receiver_upi -> users.upi_id,
--    transaction_id -> transactions.id)
SELECT TABLE_NAME, COLUMN_NAME, REFERENCED_TABLE_NAME, REFERENCED_COLUMN_NAME
FROM information_schema.KEY_COLUMN_USAGE
WHERE TABLE_SCHEMA = 'paypulse' AND REFERENCED_TABLE_NAME IS NOT NULL;

-- 3. UPI columns must have the same type everywhere (expect varchar(50) in all three rows)
SELECT TABLE_NAME, COLUMN_NAME, COLUMN_TYPE
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = 'paypulse' AND COLUMN_NAME IN ('upi_id', 'sender_upi', 'receiver_upi');

-- 4. No transaction may point to a missing user (both queries must return 0 rows)
SELECT t.id FROM transactions t LEFT JOIN users u ON t.sender_upi   = u.upi_id WHERE u.upi_id IS NULL;
SELECT t.id FROM transactions t LEFT JOIN users u ON t.receiver_upi = u.upi_id WHERE u.upi_id IS NULL;

-- 5. Account sanity: user_type values and the locked demo account
SELECT user_type, COUNT(*) AS accounts FROM users GROUP BY user_type;
SELECT upi_id, failed_attempts, locked FROM users WHERE locked = TRUE;