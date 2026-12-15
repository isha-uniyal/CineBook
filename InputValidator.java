package util;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

/**
 * Utility class providing validation methods for user inputs across CineBook.
 * Demonstrates Regular Expressions, String manipulation, and Exception Handling.
 */
public class InputValidator {

    // RFC-compliant standard email regex pattern
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    // Seat pattern: Row letter (A-Z) followed by Col number (1-99), supporting variable capacity theaters
    private static final Pattern SEAT_PATTERN = Pattern.compile("^[A-Za-z][1-9][0-9]?$");

    private InputValidator() {
    }

    /**
     * Validates whether an email string adheres to standard email format.
     */
    public static boolean isValidEmail(String email) {
        if (email == null) return false;
        return EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    /**
     * Validates that a string is neither null nor blank.
     */
    public static boolean isNotEmpty(String str) {
        return str != null && !str.trim().isEmpty();
    }

    /**
     * Validates a password (minimum 4 characters for academic demo convenience).
     */
    public static boolean isValidPassword(String password) {
        return password != null && password.trim().length() >= 4;
    }

    /**
     * Validates seat code format (e.g., A1 to D5).
     */
    public static boolean isValidSeatFormat(String seatCode) {
        if (seatCode == null) return false;
        return SEAT_PATTERN.matcher(seatCode.trim()).matches();
    }

    /**
     * Parses and validates a date string in format YYYY-MM-DD.
     */
    public static LocalDate parseDate(String dateStr) {
        if (dateStr == null || dateStr.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(dateStr.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /**
     * Parses and validates a time string in format HH:mm (e.g., 18:30).
     */
    public static LocalTime parseTime(String timeStr) {
        if (timeStr == null || timeStr.trim().isEmpty()) {
            return null;
        }
        try {
            String clean = timeStr.trim();
            if (clean.length() == 5) {
                return LocalTime.parse(clean, DateTimeFormatter.ofPattern("HH:mm"));
            } else if (clean.length() == 8) {
                return LocalTime.parse(clean, DateTimeFormatter.ofPattern("HH:mm:ss"));
            }
            return null;
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /**
     * Hashes a plain-text password using SHA-256 for secure database storage.
     * Demonstrates java.security.MessageDigest and StringBuilder byte conversion.
     */
    public static String hashPassword(String plainPassword) {
        if (plainPassword == null || plainPassword.trim().isEmpty()) {
            throw new IllegalArgumentException("Password cannot be null or empty.");
        }
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(plainPassword.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm not available", e);
        }
    }

    /**
     * Verifies a plain-text password against a stored SHA-256 hash.
     *
     * @param plainPassword Plain-text password entered by user
     * @param storedHash SHA-256 hex digest retrieved from database
     * @return true if hash matches, false otherwise
     */
    public static boolean verifyPassword(String plainPassword, String storedHash) {
        if (plainPassword == null || storedHash == null || plainPassword.trim().isEmpty() || storedHash.trim().isEmpty()) {
            return false;
        }
        return hashPassword(plainPassword).equalsIgnoreCase(storedHash.trim());
    }
}
