package service;

import database.CustomerDAO;
import model.Admin;
import model.Customer;
import model.User;
import util.InputValidator;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * CustomerService manages registration, authentication, and role validation
 * for customers and administrators in CineBook.
 * 
 * Demonstrates:
 * - Service Layer Architecture.
 * - Secure credential verification (never storing or comparing plaintext).
 * - Role-Based Access Control (RBAC) separating CUSTOMER and ADMIN privileges.
 * - Input validation & robust error handling.
 */
public class CustomerService {
    private final CustomerDAO customerDAO;

    public CustomerService() {
        this.customerDAO = new CustomerDAO();
    }

    public CustomerService(CustomerDAO customerDAO) {
        this.customerDAO = (customerDAO != null) ? customerDAO : new CustomerDAO();
    }

    /**
     * Registers a new customer after rigorous validation:
     * - Name cannot be blank.
     * - Email must be valid format and not already registered.
     * - Password must be at least 4 characters and match confirm password.
     * - Password is securely hashed using SHA-256 before storage.
     * 
     * @param name Full customer name
     * @param email Email address
     * @param password Plain-text password
     * @param confirmPassword Confirmation password
     * @return Registered Customer entity with assigned user_id
     */
    public Customer registerCustomer(String name, String email, String password, String confirmPassword) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Name cannot be empty.");
        }
        if (!InputValidator.isValidEmail(email)) {
            throw new IllegalArgumentException("Invalid email format: '" + email + "'.");
        }
        try {
            if (customerDAO.emailExists(email)) {
                throw new IllegalArgumentException("Email '" + email + "' is already registered. Please login.");
            }
        } catch (SQLException e) {
            throw new RuntimeException("Database error during email validation: " + e.getMessage(), e);
        }

        if (!InputValidator.isValidPassword(password)) {
            throw new IllegalArgumentException("Password must be at least 4 characters long.");
        }
        if (!password.equals(confirmPassword)) {
            throw new IllegalArgumentException("Passwords do not match.");
        }

        String passwordHash = InputValidator.hashPassword(password);
        Customer customer = new Customer(name.trim(), email.trim(), passwordHash);

        try {
            boolean success = customerDAO.addCustomer(customer);
            if (success) {
                return customer;
            } else {
                throw new RuntimeException("Failed to register customer in database.");
            }
        } catch (SQLException e) {
            throw new RuntimeException("Database error during customer registration: " + e.getMessage(), e);
        }
    }

    /**
     * Authenticates a customer by email and password.
     * 
     * @param email Customer email
     * @param password Plain-text password
     * @return Authenticated Customer object, or null if credentials fail
     * @throws SecurityException if credentials belong to an ADMIN account instead
     */
    public Customer loginCustomer(String email, String password) {
        if (!InputValidator.isNotEmpty(email) || !InputValidator.isNotEmpty(password)) {
            return null;
        }

        String passwordHash = InputValidator.hashPassword(password);
        try {
            User user = customerDAO.authenticateUser(email, passwordHash);
            if (user == null) {
                return null;
            }

            if (user instanceof Customer) {
                return (Customer) user;
            } else {
                // Prevent admin accounts from logging into customer portal
                throw new SecurityException("The provided account has Administrative privileges. Please use Admin Login.");
            }
        } catch (SQLException e) {
            System.err.println("[CustomerService ERROR] Database failure during login: " + e.getMessage());
            return null;
        }
    }

    /**
     * Authenticates an administrator by email and password.
     * 
     * @param email Admin email
     * @param password Plain-text password
     * @return Authenticated Admin object, or null if credentials fail
     * @throws SecurityException if credentials belong to a non-admin account
     */
    public Admin loginAdmin(String email, String password) {
        if (!InputValidator.isNotEmpty(email) || !InputValidator.isNotEmpty(password)) {
            return null;
        }

        String passwordHash = InputValidator.hashPassword(password);
        try {
            User user = customerDAO.authenticateUser(email, passwordHash);
            if (user == null) {
                return null;
            }

            if (user instanceof Admin) {
                return (Admin) user;
            } else {
                // Deny access if customer tries to log into admin portal
                throw new SecurityException("Access Denied: Account does not have administrative privileges.");
            }
        } catch (SQLException e) {
            System.err.println("[CustomerService ERROR] Database failure during admin login: " + e.getMessage());
            return null;
        }
    }

    /**
     * Checks if an email is registered.
     */
    public boolean emailExists(String email) {
        try {
            return customerDAO.emailExists(email);
        } catch (SQLException e) {
            return false;
        }
    }

    /**
     * Retrieves customer details by ID.
     */
    public Customer getCustomerById(int customerId) {
        try {
            return customerDAO.getCustomerById(customerId);
        } catch (SQLException e) {
            return null;
        }
    }

    /**
     * Retrieves all registered customers.
     */
    public List<Customer> getAllCustomers() {
        try {
            return customerDAO.getAllCustomers();
        } catch (SQLException e) {
            System.err.println("[CustomerService ERROR] Failed to fetch customers: " + e.getMessage());
            return new ArrayList<>();
        }
    }
}
