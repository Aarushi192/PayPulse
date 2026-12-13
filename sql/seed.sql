-- Demo data. Run schema.sql first, then this file.
-- Person B and C: add your own demo rows BELOW the users (transactions need users to exist first).
USE paypulse;

-- ===== Person A: demo accounts (PINs are plain text in this project) =====
INSERT INTO users (upi_id, name, pin_hash, balance, failed_attempts, locked, daily_spent, user_type) VALUES
                                                                                                         ('ravi@upi',     'Ravi Kumar',   '1234',  5000.00, 0, FALSE, 0.00, 'REGULAR'),
                                                                                                         ('anita@upi',    'Anita Sharma', '1111', 12000.00, 0, FALSE, 0.00, 'REGULAR'),
                                                                                                         ('sita@upi',     'Sita Ram',     '5678',   750.50, 0, FALSE, 0.00, 'REGULAR'),
                                                                                                         ('shop@upi',     'Sharma Store', '4321', 90000.00, 0, FALSE, 0.00, 'MERCHANT'),
                                                                                                         ('citymart@upi', 'City Mart',    '9999', 50000.00, 0, FALSE, 0.00, 'MERCHANT'),
                                                                                                         ('locked@upi',   'Locked User',  '0000',   100.00, 3, TRUE,  0.00, 'REGULAR');