package model;

import java.sql.Timestamp;

/**
 * Customer entity inheriting from User.
 * 
 * Demonstrates:
 * - Inheritance (class Customer extends User).
 * - Constructor Chaining and super keyword.
 * - Method Overriding (@Override getRoleDisplayName).
 * - Runtime Polymorphism.
 */
public class Customer extends User {
    private Timestamp registrationDate;

    // Default constructor
    public Customer() {
        super(0, "New Customer", "customer@cinebook.com", "", "CUSTOMER");
        this.registrationDate = new Timestamp(System.currentTimeMillis());
    }

    // Constructor without userId (new registration before database generated key)
    public Customer(String name, String email, String passwordHash) {
        super(0, name, email, passwordHash, "CUSTOMER");
        this.registrationDate = new Timestamp(System.currentTimeMillis());
    }

    // Parameterized constructor using super keyword
    public Customer(int userId, String name, String email, String passwordHash) {
        super(userId, name, email, passwordHash, "CUSTOMER");
        this.registrationDate = new Timestamp(System.currentTimeMillis());
    }

    // Full constructor including registration timestamp
    public Customer(int userId, String name, String email, String passwordHash, Timestamp registrationDate) {
        super(userId, name, email, passwordHash, "CUSTOMER");
        this.registrationDate = (registrationDate != null) ? registrationDate : new Timestamp(System.currentTimeMillis());
    }

    // Overriding abstract method from User (Dynamic Method Dispatch)
    @Override
    public String getRoleDisplayName() {
        return "CineBook Customer";
    }

    @Override
    public String getDisplayDetails() {
        return String.format("Customer [ID: %d | Name: %s | Email: %s | Role: %s | Registered: %s]",
                userId, name, email, getRoleDisplayName(), registrationDate);
    }

    public Timestamp getRegistrationDate() {
        return registrationDate;
    }

    public void setRegistrationDate(Timestamp registrationDate) {
        this.registrationDate = registrationDate;
    }

    @Override
    public String toString() {
        return getDisplayDetails();
    }
}
