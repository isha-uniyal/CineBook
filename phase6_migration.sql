-- ========================================================
-- CineBook: Database Schema Migration for Phase 6
-- Adds cancellation tracking columns and archived seats table
-- ========================================================

USE cinebook_db;

-- 1. Safely add cancellation_date and refund_amount to bookings if not already present
SET @exist_cancel_date := (
    SELECT COUNT(*) FROM information_schema.COLUMNS 
    WHERE TABLE_SCHEMA = 'cinebook_db' 
      AND TABLE_NAME = 'bookings' 
      AND COLUMN_NAME = 'cancellation_date'
);

SET @sql_add_cancel_date := IF(@exist_cancel_date = 0, 
    'ALTER TABLE bookings ADD COLUMN cancellation_date TIMESTAMP NULL DEFAULT NULL', 
    'SELECT "Column cancellation_date already exists"'
);
PREPARE stmt1 FROM @sql_add_cancel_date;
EXECUTE stmt1;
DEALLOCATE PREPARE stmt1;

SET @exist_refund_amt := (
    SELECT COUNT(*) FROM information_schema.COLUMNS 
    WHERE TABLE_SCHEMA = 'cinebook_db' 
      AND TABLE_NAME = 'bookings' 
      AND COLUMN_NAME = 'refund_amount'
);

SET @sql_add_refund_amt := IF(@exist_refund_amt = 0, 
    'ALTER TABLE bookings ADD COLUMN refund_amount DECIMAL(10, 2) NOT NULL DEFAULT 0.00', 
    'SELECT "Column refund_amount already exists"'
);
PREPARE stmt2 FROM @sql_add_refund_amt;
EXECUTE stmt2;
DEALLOCATE PREPARE stmt2;

-- 2. Create cancelled_booking_seats table to preserve historical seats
CREATE TABLE IF NOT EXISTS cancelled_booking_seats (
    id INT AUTO_INCREMENT PRIMARY KEY,
    booking_id VARCHAR(20) NOT NULL,
    show_id INT NOT NULL,
    seat_number VARCHAR(10) NOT NULL,
    cancelled_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cancelseat_booking FOREIGN KEY (booking_id) 
        REFERENCES bookings (booking_id) ON DELETE CASCADE,
    CONSTRAINT fk_cancelseat_show FOREIGN KEY (show_id) 
        REFERENCES shows (show_id) ON DELETE CASCADE,
    INDEX idx_cancelseats_booking (booking_id),
    INDEX idx_cancelseats_show (show_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
