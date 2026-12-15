package test;

import model.*;
import util.MovieComparators;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * ModelTest demonstrates and verifies all Phase 2 Object-Oriented Programming (OOP)
 * concepts and domain model behaviors in CineBook without requiring an active MySQL database.
 */
public class ModelTest {

    public static void main(String[] args) {
        System.out.println("=======================================================================");
        System.out.println("            CINEBOOK - PHASE 2: OOP & MODEL VERIFICATION               ");
        System.out.println("=======================================================================\n");

        int testsPassed = 0;
        int totalTests = 0;

        // --------------------------------------------------------------------
        // 1 & 7. Creating Customer objects & Constructor Overloading
        // --------------------------------------------------------------------
        System.out.println("[TEST 1 & 7] Customer Object Creation & Constructor Overloading");
        Customer customerDefault = new Customer();
        Customer customerParam = new Customer(1, "Alice Walker", "alice@example.com", "hashPass123");
        Customer customerFull = new Customer(2, "Charlie Brown", "charlie@example.com", "hashPass456", new Timestamp(System.currentTimeMillis()));

        System.out.println("  Default Customer : " + customerDefault);
        System.out.println("  Param Customer   : " + customerParam);
        System.out.println("  Full Customer    : " + customerFull);
        assertTrue(customerParam.getUserId() == 1, "Customer ID should be 1");
        assertTrue(customerParam.getName().equals("Alice Walker"), "Customer name matches");
        testsPassed++;
        totalTests++;

        // --------------------------------------------------------------------
        // 2 & 8. Creating Admin objects & Inheritance
        // --------------------------------------------------------------------
        System.out.println("\n[TEST 2 & 8] Admin Object Creation & Inheritance (Admin extends User)");
        Admin admin = new Admin(99, "David Boss", "david.admin@cinebook.com", "adminSecretHash", "Headquarters", 1);
        System.out.println("  Admin Details    : " + admin);
        assertTrue(admin instanceof User, "Admin must be an instance of User (Inheritance)");
        assertTrue(customerParam instanceof User, "Customer must be an instance of User (Inheritance)");
        assertTrue(admin.getDepartment().equals("Headquarters"), "Admin department matches");
        testsPassed++;
        totalTests++;

        // --------------------------------------------------------------------
        // 9 & 10. Method Overriding & Runtime Polymorphism (Dynamic Dispatch)
        // --------------------------------------------------------------------
        System.out.println("\n[TEST 9 & 10] Method Overriding & Runtime Polymorphism");
        User polyUser1 = new Customer(101, "Emma Watson", "emma@cinebook.com", "pwd123");
        User polyUser2 = new Admin(201, "James Cameron", "james@cinebook.com", "pwd456", "Production", 2);

        System.out.println("  polyUser1.getRoleDisplayName() -> " + polyUser1.getRoleDisplayName());
        System.out.println("  polyUser2.getRoleDisplayName() -> " + polyUser2.getRoleDisplayName());

        assertTrue(polyUser1.getRoleDisplayName().equals("CineBook Customer"), "Customer overrides getRoleDisplayName()");
        assertTrue(polyUser2.getRoleDisplayName().equals("System Administrator"), "Admin overrides getRoleDisplayName()");
        testsPassed++;
        totalTests++;

        // --------------------------------------------------------------------
        // 3. Creating Movie objects with sample catalog
        // --------------------------------------------------------------------
        System.out.println("\n[TEST 3] Movie Object Creation with Realistic Catalog");
        Movie m1 = new Movie(1, "Interstellar", "Sci-Fi", 169, "English", 8.7, 250.0);
        Movie m2 = new Movie(2, "Inception", "Sci-Fi", 148, "English", 8.8, 220.0);
        Movie m3 = new Movie(3, "The Dark Knight", "Action", 152, "English", 9.0, 300.0);
        Movie m4 = new Movie(4, "Avatar", "Action/Sci-Fi", 162, "English", 7.9, 180.0);

        System.out.println("  " + m1);
        System.out.println("  " + m2);
        System.out.println("  " + m3);
        System.out.println("  " + m4);
        assertTrue(m1.getTitle().equals("Interstellar"), "Movie 1 title matches");
        testsPassed++;
        totalTests++;

        // --------------------------------------------------------------------
        // 11. Comparable Sorting: Natural Ordering by Title (Alphabetical)
        // --------------------------------------------------------------------
        System.out.println("\n[TEST 11] Comparable<Movie> Natural Ordering (Alphabetical by Title)");
        List<Movie> movieList = new ArrayList<>(Arrays.asList(m1, m2, m3, m4));
        Collections.sort(movieList); // uses Movie.compareTo()

        System.out.println("  After Collections.sort(movieList):");
        for (Movie m : movieList) {
            System.out.println("    " + m);
        }

        assertTrue(movieList.get(0).getTitle().equals("Avatar"), "1st must be Avatar");
        assertTrue(movieList.get(1).getTitle().equals("Inception"), "2nd must be Inception");
        assertTrue(movieList.get(2).getTitle().equals("Interstellar"), "3rd must be Interstellar");
        assertTrue(movieList.get(3).getTitle().equals("The Dark Knight"), "4th must be The Dark Knight");
        testsPassed++;
        totalTests++;

        // --------------------------------------------------------------------
        // 12. Comparator Sorting: Rating Descending & Price Ascending
        // --------------------------------------------------------------------
        System.out.println("\n[TEST 12A] Comparator Sorting: BY_RATING (Highest Rating First)");
        movieList.sort(MovieComparators.BY_RATING);
        for (Movie m : movieList) {
            System.out.printf("    Rating: %-4.1f/10 | %s%n", m.getRating(), m.getTitle());
        }
        assertTrue(movieList.get(0).getTitle().equals("The Dark Knight"), "Highest rated is The Dark Knight (9.0)");
        assertTrue(movieList.get(3).getTitle().equals("Avatar"), "Lowest rated is Avatar (7.9)");

        System.out.println("\n[TEST 12B] Comparator Sorting: BY_PRICE (Cheapest First)");
        movieList.sort(MovieComparators.BY_PRICE);
        for (Movie m : movieList) {
            System.out.printf("    Rs. %-6.2f | %s%n", m.getTicketPrice(), m.getTitle());
        }
        assertTrue(movieList.get(0).getTitle().equals("Avatar"), "Cheapest is Avatar (Rs. 180.00)");
        assertTrue(movieList.get(3).getTitle().equals("The Dark Knight"), "Most expensive is The Dark Knight (Rs. 300.00)");
        testsPassed++;
        totalTests++;

        // --------------------------------------------------------------------
        // 4. Creating Show objects
        // --------------------------------------------------------------------
        System.out.println("\n[TEST 4] Show Object Creation");
        Show show1 = new Show(10, 1, "Interstellar", LocalDate.of(2026, 12, 1), LocalTime.of(18, 30), 2, 20, 250.0);
        System.out.println("  " + show1);
        assertTrue(show1.getScreenNumber() == 2, "Screen number is 2");
        assertTrue(show1.getTotalSeats() == 20, "Total seats is 20");
        testsPassed++;
        totalTests++;

        // --------------------------------------------------------------------
        // 5 & 6. Creating Booking and BookingSeat objects
        // --------------------------------------------------------------------
        System.out.println("\n[TEST 5 & 6] Booking & BookingSeat Object Creation");
        Booking booking = new Booking("B1001", 1, "Alice Walker", 10, "Interstellar",
                LocalDate.of(2026, 12, 1), LocalTime.of(18, 30), 2,
                Arrays.asList("A1", "A2"), 250.0, 500.0,
                new Timestamp(System.currentTimeMillis()), "CONFIRMED");

        BookingSeat seat1 = new BookingSeat(1, "B1001", 10, "A1");
        BookingSeat seat2 = new BookingSeat(2, "B1001", 10, "A2");

        System.out.println("  " + booking);
        System.out.println("  " + seat1);
        System.out.println("  " + seat2);
        assertTrue(booking.getSeatNumbers().size() == 2, "Booking has 2 seats");
        assertTrue(booking.getTotalAmount() == 500.0, "Total amount is 500.0");
        testsPassed++;
        totalTests++;

        // --------------------------------------------------------------------
        // 13. Object Validation and Exception Handling
        // --------------------------------------------------------------------
        System.out.println("\n[TEST 13] Object Attribute Validation (IllegalArgumentException Checks)");
        int validationPassed = 0;

        // Validation A: Empty title
        try {
            new Movie("", "Sci-Fi", 120, "English", 8.0, 200.0);
            System.err.println("  FAILED: Allowed empty title");
        } catch (IllegalArgumentException e) {
            System.out.println("  PASSED: Rejected empty movie title -> " + e.getMessage());
            validationPassed++;
        }

        // Validation B: Negative duration
        try {
            new Movie("Dune", "Sci-Fi", -10, "English", 8.0, 200.0);
            System.err.println("  FAILED: Allowed negative duration");
        } catch (IllegalArgumentException e) {
            System.out.println("  PASSED: Rejected negative duration -> " + e.getMessage());
            validationPassed++;
        }

        // Validation C: Out of range rating (> 10)
        try {
            new Movie("Dune", "Sci-Fi", 150, "English", 12.5, 200.0);
            System.err.println("  FAILED: Allowed rating 12.5");
        } catch (IllegalArgumentException e) {
            System.out.println("  PASSED: Rejected rating > 10.0 -> " + e.getMessage());
            validationPassed++;
        }

        // Validation D: Negative ticket price
        try {
            new Movie("Dune", "Sci-Fi", 150, "English", 8.0, -50.0);
            System.err.println("  FAILED: Allowed negative ticket price");
        } catch (IllegalArgumentException e) {
            System.out.println("  PASSED: Rejected negative ticket price -> " + e.getMessage());
            validationPassed++;
        }

        // Validation E: Non-positive screen number on Show
        try {
            new Show(1, 1, "Movie", LocalDate.now(), LocalTime.now(), 0, 20, 200.0);
            System.err.println("  FAILED: Allowed screen number 0");
        } catch (IllegalArgumentException e) {
            System.out.println("  PASSED: Rejected screen number <= 0 -> " + e.getMessage());
            validationPassed++;
        }

        assertTrue(validationPassed == 5, "All 5 validation edge cases must throw IllegalArgumentException");
        testsPassed++;
        totalTests++;

        // --------------------------------------------------------------------
        // 14. Interface Polymorphism via Displayable
        // --------------------------------------------------------------------
        System.out.println("\n[TEST 14] Interface Polymorphism via Displayable Interface");
        List<Displayable> displayables = new ArrayList<>();
        displayables.add(customerParam);
        displayables.add(admin);
        displayables.add(m1);
        displayables.add(show1);
        displayables.add(booking);

        for (Displayable item : displayables) {
            System.out.println("  [Displayable] " + item.getDisplayDetails());
            assertTrue(item.getDisplayDetails() != null && !item.getDisplayDetails().isEmpty(), "Display details must be non-empty");
        }
        testsPassed++;
        totalTests++;

        // --------------------------------------------------------------------
        // Final Results Summary
        // --------------------------------------------------------------------
        System.out.println("\n=======================================================================");
        System.out.printf("  TOTAL VERIFICATION SUITES RUN : %d%n", totalTests);
        System.out.printf("  SUITES PASSED                : %d%n", testsPassed);
        System.out.printf("  SUITES FAILED                : %d%n", (totalTests - testsPassed));
        if (testsPassed == totalTests) {
            System.out.println("  PHASE 2 STATUS               : ALL OOP & MODEL TESTS PASSED! [100%]");
        } else {
            System.out.println("  PHASE 2 STATUS               : SOME TESTS FAILED. CHECK LOGS.");
        }
        System.out.println("=======================================================================");
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError("Assertion Failed: " + message);
        }
    }
}
