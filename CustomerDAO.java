package database;

import model.Customer;
import model.User;
import util.InputValidator;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * CustomerDAO handles all database operations for customer accounts in the 'users' table.
 * 
 * Demonstrates:
 * - Data Access Object (DAO) pattern.
 * - Enforcing Unique constraints (unique email) at database level.
 * - Preventing plaintext password storage via SHA-256 cryptographic hashing.
 * - PreparedStatement and try-with-resources.
 */
public class CustomerDAO {

    /**
     * Checks if an email is already registered in the users table.
     * 
     * @param email Email to verify
     * @return true if email exists, false otherwise
     * @throws SQLException if a database error occurs
     */
    public boolean emailExists(String email) throws SQLException {
        if (email == null || email.trim().isEmpty()) return false;
        String sql = "SELECT COUNT(*) FROM users WHERE LOWER(email) = LOWER(?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, email.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1) > 0;
                }
            }
        }
        return false;
    }

    /**
     * Inserts a new Customer into the users table.
     * Automatically ensures password is saved as a SHA-256 digest, never in plaintext.
     * Sets the auto-generated user_id on the Customer object.
     * 
     * @param customer Customer entity to insert
     * @return true if inserted successfully, false otherwise
     * @throws SQLException if a database error occurs (e.g. duplicate email unique violation)
     */
    public boolean addCustomer(Customer customer) throws SQLException {
        if (customer == null) {
            throw new IllegalArgumentException("Cannot insert a null customer.");
        }

        String rawOrHashed = customer.getPasswordHash();
        if (rawOrHashed == null || rawOrHashed.trim().isEmpty()) {
            throw new IllegalArgumentException("Customer password or hash cannot be null or empty.");
        }

        // If not already a 64-character SHA-256 hex string, validate and hash it
        String trimmedSecret = rawOrHashed.trim();
        String hash;
        if (trimmedSecret.length() == 64 && trimmedSecret.matches("^[0-9a-fA-F]{64}$")) {
            hash = trimmedSecret.toLowerCase();
        } else {
            if (trimmedSecret.length() < 4) {
                throw new IllegalArgumentException("Password must be at least 4 characters.");
            }
            hash = InputValidator.hashPassword(trimmedSecret);
            customer.setPasswordHash(hash);
        }

        if (customer.getEmail() == null || customer.getEmail().trim().isEmpty()) {
            throw new IllegalArgumentException("Customer email cannot be null or empty.");
        }
        String normalizedEmail = customer.getEmail().trim().toLowerCase();
        customer.setEmail(normalizedEmail);

        String sql = "INSERT INTO users (name, email, password_hash, role) VALUES (?, ?, ?, 'CUSTOMER')";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, customer.getName());
            ps.setString(2, normalizedEmail);
            ps.setString(3, hash);

            int affectedRows = ps.executeUpdate();
            if (affectedRows > 0) {
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) {
                        customer.setUserId(rs.getInt(1));
                    }
                }
                return true;
            }
            return false;
        }
    }

    /**
     * Retrieves a customer by user ID.
     * 
     * @param userId Primary key ID
     * @return Customer object or null if not found
     * @throws SQLException if a database error occurs
     */
    public Customer getCustomerById(int userId) throws SQLException {
        String sql = "SELECT user_id, name, email, password_hash, created_at " +
                     "FROM users WHERE user_id = ? AND role = 'CUSTOMER'";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, userId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return extractCustomerFromResultSet(rs);
                }
            }
        }
        return null;
    }

    /**
     * Retrieves a customer by email address (case-insensitive).
     * 
     * @param email Customer's email
     * @return Customer object or null if not found
     * @throws SQLException if a database error occurs
     */
    public Customer getCustomerByEmail(String email) throws SQLException {
        if (email == null || email.trim().isEmpty()) return null;
        String sql = "SELECT user_id, name, email, password_hash, created_at " +
                     "FROM users WHERE LOWER(email) = LOWER(?) AND role = 'CUSTOMER'";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, email.trim());

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return extractCustomerFromResultSet(rs);
                }
            }
        }
        return null;
    }

    /**
     * Retrieves all registered customer accounts.
     * 
     * @return List of all Customer objects
     * @throws SQLException if a database error occurs
     */
    public List<Customer> getAllCustomers() throws SQLException {
        List<Customer> customers = new ArrayList<>();
        String sql = "SELECT user_id, name, email, password_hash, created_at " +
                     "FROM users WHERE role = 'CUSTOMER' ORDER BY user_id ASC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                customers.add(extractCustomerFromResultSet(rs));
            }
        }
        return customers;
    }

    /**
     * Authenticates a user by email and password hash.
     * 
     * @param email User email
     * @param passwordHash SHA-256 password hash
     * @return User object or null if credentials do not match
     * @throws SQLException if a database error occurs
     */
    public User authenticateUser(String email, String passwordHash) throws SQLException {
        if (email == null || email.trim().isEmpty() || passwordHash == null || passwordHash.trim().isEmpty()) {
            return null;
        }

        String sql = "SELECT user_id, name, email, password_hash, role, created_at " +
                     "FROM users WHERE LOWER(email) = LOWER(?) AND password_hash = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, email.trim());
            ps.setString(2, passwordHash.trim());

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    int id = rs.getInt("user_id");
                    String name = rs.getString("name");
                    String userEmail = rs.getString("email");
                    String hash = rs.getString("password_hash");
                    String role = rs.getString("role");
                    Timestamp createdAt = rs.getTimestamp("created_at");

                    if ("ADMIN".equalsIgnoreCase(role)) {
                        return new model.Admin(id, name, userEmail, hash, "Administration", 1);
                    } else {
                        return new Customer(id, name, userEmail, hash, createdAt);
                    }
                }
            }
        }
        return null;
    }

    private Customer extractCustomerFromResultSet(ResultSet rs) throws SQLException {
        return new Customer(
                rs.getInt("user_id"),
                rs.getString("name"),
                rs.getString("email"),
                rs.getString("password_hash"),
                rs.getTimestamp("created_at")
        );
    }
}
