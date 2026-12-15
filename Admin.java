package model;

/**
 * Admin entity inheriting from User.
 * 
 * Demonstrates:
 * - Inheritance (class Admin extends User).
 * - super keyword for constructor invocation.
 * - Method Overriding (getRoleDisplayName()).
 * - Runtime Polymorphism when manipulated via a User superclass reference.
 */
public class Admin extends User {
    private String department;
    private int adminLevel; // e.g. 1 = Super Admin, 2 = Branch Admin

    // Default Constructor
    public Admin() {
        super(0, "System Admin", "admin@cinebook.com", "", "ADMIN");
        this.department = "Operations";
        this.adminLevel = 1;
    }

    // Constructor without userId
    public Admin(String name, String email, String passwordHash, String department, int adminLevel) {
        super(0, name, email, passwordHash, "ADMIN");
        setDepartment(department);
        setAdminLevel(adminLevel);
    }

    // Fully parameterized constructor
    public Admin(int userId, String name, String email, String passwordHash, String department, int adminLevel) {
        super(userId, name, email, passwordHash, "ADMIN");
        setDepartment(department);
        setAdminLevel(adminLevel);
    }

    // Overriding abstract method from User (Polymorphic behavior)
    @Override
    public String getRoleDisplayName() {
        return "System Administrator";
    }

    @Override
    public String getDisplayDetails() {
        return String.format("Admin [ID: %d | Name: %s | Email: %s | Role: %s | Dept: %s | Level: %d]",
                userId, name, email, getRoleDisplayName(), department, adminLevel);
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        if (department == null || department.trim().isEmpty()) {
            this.department = "General Administration";
        } else {
            this.department = department.trim();
        }
    }

    public int getAdminLevel() {
        return adminLevel;
    }

    public void setAdminLevel(int adminLevel) {
        if (adminLevel <= 0) {
            this.adminLevel = 1;
        } else {
            this.adminLevel = adminLevel;
        }
    }

    @Override
    public String toString() {
        return getDisplayDetails();
    }
}
