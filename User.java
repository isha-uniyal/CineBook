package model;

/**
 * User represents the abstract base class for any user in CineBook.
 * 
 * Demonstrates:
 * - Abstraction (cannot be instantiated directly).
 * - Encapsulation (protected fields, validated getters/setters).
 * - Polymorphism (abstract method getRoleDisplayName()).
 * - Interface implementation (Displayable).
 */
public abstract class User implements Displayable {
    protected int userId;
    protected String name;
    protected String email;
    protected String passwordHash;
    protected String role; // "CUSTOMER" or "ADMIN"

    // Default Constructor
    public User() {
        this(0, "Unnamed User", "unknown@cinebook.com", "", "USER");
    }

    // Constructor without userId (for new registrations before auto-generated ID)
    public User(String name, String email, String passwordHash, String role) {
        this(0, name, email, passwordHash, role);
    }

    // Fully Parameterized Constructor
    public User(int userId, String name, String email, String passwordHash, String role) {
        this.userId = userId;
        setName(name);
        setEmail(email);
        this.passwordHash = (passwordHash != null) ? passwordHash : "";
        this.role = (role != null && !role.trim().isEmpty()) ? role.trim().toUpperCase() : "CUSTOMER";
    }

    /**
     * Abstract method forcing concrete subclasses to declare their role title.
     * Demonstrates Abstraction and Dynamic Method Dispatch.
     */
    public abstract String getRoleDisplayName();

    // Interface method implementation
    @Override
    public String getDisplayDetails() {
        return String.format("User [ID: %d | Name: %s | Email: %s | Role: %s]",
                userId, name, email, getRoleDisplayName());
    }

    // Getters and Setters with Encapsulation & Validation
    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("User name cannot be null or empty.");
        }
        this.name = name.trim();
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            throw new IllegalArgumentException("User email cannot be null or empty.");
        }
        this.email = email.trim();
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = (passwordHash != null) ? passwordHash : "";
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        if (role == null || role.trim().isEmpty()) {
            throw new IllegalArgumentException("User role cannot be null or empty.");
        }
        this.role = role.trim().toUpperCase();
    }

    @Override
    public String toString() {
        return getDisplayDetails();
    }
}
