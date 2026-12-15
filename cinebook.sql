-- ========================================================
-- CineBook: Movie Ticket Booking System - Database Script
-- Target DBMS: MySQL 8.0+ (InnoDB)
-- Database Name: cinebook_db
-- Phase 3: Relational Schema Design & Initial Seed Data
-- ========================================================  

-- Step 1: Create Database
CREATE DATABASE IF NOT EXISTS cinebook_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE cinebook_db;

-- Step 2: Drop Tables in Reverse Dependency Order (Foreign Key Safe)
DROP TABLE IF EXISTS cancelled_booking_seats;
DROP TABLE IF EXISTS booking_seats;
DROP TABLE IF EXISTS bookings;
DROP TABLE IF EXISTS shows;
DROP TABLE IF EXISTS movies;
DROP TABLE IF EXISTS users;

-- --------------------------------------------------------
-- Table 1: users
-- Stores account records for both Customers and Administrators
-- --------------------------------------------------------
CREATE TABLE users (
    user_id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL COMMENT 'SHA-256 hashed password digest',
    role VARCHAR(20) NOT NULL DEFAULT 'CUSTOMER',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_user_role CHECK (role IN ('CUSTOMER', 'ADMIN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- --------------------------------------------------------
-- Table 2: movies
-- Stores movie catalog records with ratings and pricing
-- --------------------------------------------------------
CREATE TABLE movies (
    movie_id INT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(150) NOT NULL,
    genre VARCHAR(80) NOT NULL,
    duration INT NOT NULL COMMENT 'Duration in minutes',
    language VARCHAR(50) NOT NULL,
    rating DECIMAL(3, 1) NOT NULL COMMENT 'Rating out of 10.0',
    ticket_price DECIMAL(10, 2) NOT NULL COMMENT 'Base ticket price in INR',
    CONSTRAINT chk_movie_duration CHECK (duration > 0),
    CONSTRAINT chk_movie_rating CHECK (rating >= 0.0 AND rating <= 10.0),
    CONSTRAINT chk_movie_price CHECK (ticket_price > 0.00),
    INDEX idx_movies_title (title)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- --------------------------------------------------------
-- Table 3: shows
-- Stores screening sessions. Consistent with Show model attributes
-- (includes ticket_price matching Show model's ticketPrice field)
-- --------------------------------------------------------
CREATE TABLE shows (
    show_id INT AUTO_INCREMENT PRIMARY KEY,
    movie_id INT NOT NULL,
    show_date DATE NOT NULL,
    show_time TIME NOT NULL,
    screen_number INT NOT NULL,
    total_seats INT NOT NULL DEFAULT 20,
    ticket_price DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    CONSTRAINT fk_shows_movie FOREIGN KEY (movie_id) 
        REFERENCES movies (movie_id) ON DELETE CASCADE,
    CONSTRAINT chk_show_screen CHECK (screen_number > 0),
    CONSTRAINT chk_show_seats CHECK (total_seats > 0),
    CONSTRAINT chk_show_price CHECK (ticket_price >= 0.00),
    INDEX idx_shows_movie (movie_id),
    INDEX idx_shows_schedule (show_date, show_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- --------------------------------------------------------
-- Table 4: bookings
-- Stores customer ticket booking orders
-- Phase 6: Includes cancellation_date and refund_amount
-- --------------------------------------------------------
CREATE TABLE bookings (
    booking_id VARCHAR(20) PRIMARY KEY,
    user_id INT NOT NULL,
    show_id INT NOT NULL,
    total_amount DECIMAL(10, 2) NOT NULL,
    booking_date TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    status VARCHAR(20) NOT NULL DEFAULT 'CONFIRMED',
    cancellation_date TIMESTAMP NULL DEFAULT NULL,
    refund_amount DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    CONSTRAINT fk_bookings_user FOREIGN KEY (user_id) 
        REFERENCES users (user_id) ON DELETE CASCADE,
    CONSTRAINT fk_bookings_show FOREIGN KEY (show_id) 
        REFERENCES shows (show_id) ON DELETE CASCADE,
    CONSTRAINT chk_booking_status CHECK (status IN ('CONFIRMED', 'CANCELLED')),
    CONSTRAINT chk_booking_amount CHECK (total_amount >= 0.00),
    INDEX idx_bookings_user (user_id),
    INDEX idx_bookings_show (show_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- --------------------------------------------------------
-- Table 5: booking_seats
-- Stores currently active reserved seats per show.
-- Uniqueness constraint uk_show_seat enforces that a seat cannot
-- be double-booked for the same screening session.
-- --------------------------------------------------------
CREATE TABLE booking_seats (
    booking_seat_id INT AUTO_INCREMENT PRIMARY KEY,
    booking_id VARCHAR(20) NOT NULL,
    show_id INT NOT NULL,
    seat_number VARCHAR(10) NOT NULL,
    CONSTRAINT fk_seat_booking FOREIGN KEY (booking_id) 
        REFERENCES bookings (booking_id) ON DELETE CASCADE,
    CONSTRAINT fk_seat_show FOREIGN KEY (show_id) 
        REFERENCES shows (show_id) ON DELETE CASCADE,
    CONSTRAINT uk_show_seat UNIQUE (show_id, seat_number),
    INDEX idx_seats_booking (booking_id),
    INDEX idx_seats_show (show_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- --------------------------------------------------------
-- Table 6: cancelled_booking_seats
-- Phase 6: Preserves historical seat reservations for cancelled
-- bookings after their active holds are released from booking_seats.
-- --------------------------------------------------------
CREATE TABLE cancelled_booking_seats (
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

-- ========================================================
-- INITIAL SEED DATA
-- Passwords hashed using standard SHA-256:
-- admin123 -> 240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9
-- demo123  -> d3ad9315b7be5dd53b31a273b3b3aba5defe700808305aa16a3062b76658a791
-- ========================================================

-- Users: Admin and Demo Customer
INSERT INTO users (name, email, password_hash, role) VALUES 
('System Administrator', 'admin@cinebook.com', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'ADMIN'),
('Demo Customer', 'demo@cinebook.com', 'd3ad9315b7be5dd53b31a273b3b3aba5defe700808305aa16a3062b76658a791', 'CUSTOMER');

-- Movies Catalog
INSERT INTO movies (title, genre, duration, language, rating, ticket_price) VALUES
('Interstellar', 'Sci-Fi / Adventure', 169, 'English', 8.7, 250.00),
('Inception', 'Sci-Fi / Action', 148, 'English', 8.8, 220.00),
('The Dark Knight', 'Action / Crime', 152, 'English', 9.0, 300.00),
('Avatar', 'Action / Sci-Fi', 162, 'English', 7.9, 180.00),
('Oppenheimer', 'Biography / Drama', 180, 'English', 8.9, 280.00);

-- Shows for current/upcoming screenings (20 seats each: rows A-D, cols 1-5)
INSERT INTO shows (movie_id, show_date, show_time, screen_number, total_seats, ticket_price) VALUES
(1, CURRENT_DATE(), '14:00:00', 1, 20, 250.00),
(1, CURRENT_DATE(), '18:00:00', 2, 20, 250.00),
(2, CURRENT_DATE(), '15:30:00', 3, 20, 220.00),
(2, DATE_ADD(CURRENT_DATE(), INTERVAL 1 DAY), '19:00:00', 1, 20, 220.00),
(3, CURRENT_DATE(), '17:00:00', 2, 20, 300.00),
(3, DATE_ADD(CURRENT_DATE(), INTERVAL 1 DAY), '20:30:00', 3, 20, 300.00),
(4, DATE_ADD(CURRENT_DATE(), INTERVAL 1 DAY), '16:00:00', 1, 20, 180.00),
(5, CURRENT_DATE(), '11:00:00', 2, 20, 280.00);

-- Initial sample confirmed booking for Demo Customer (user_id = 2) for Show 1 (Seats A1, A2)
INSERT INTO bookings (booking_id, user_id, show_id, total_amount, status) VALUES
('B1001', 2, 1, 500.00, 'CONFIRMED');

INSERT INTO booking_seats (booking_id, show_id, seat_number) VALUES
('B1001', 1, 'A1'),
('B1001', 1, 'A2');
