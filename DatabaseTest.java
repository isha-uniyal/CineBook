package test;

import database.*;
import model.Booking;
import model.BookingSeat;
import model.Customer;
import model.Movie;
import model.Show;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;

/**
 * DatabaseTest performs integration testing of all Phase 3 JDBC operations
 * and MySQL constraints against the running cinebook_db database.
 */
public class DatabaseTest {
    private static int totalTests = 0;
    private static int passedTests = 0;

    public static void main(String[] args) {
        System.out.println("=======================================================================");
        System.out.println("            CINEBOOK - PHASE 3: DATABASE & JDBC VERIFICATION           ");
        System.out.println("=======================================================================\n");

        // Pre-flight Connection Check
        System.out.print("[PRE-FLIGHT] Checking MySQL Database Connectivity ... ");
        if (!DBConnection.testConnection()) {
            System.out.println("FAILED!");
            System.err.println("\n[BLOCKER] Cannot establish connection to MySQL Server.");
            System.err.println("Please ensure:");
            System.err.println("  1. MySQL Service (MySQL80) is running on localhost:3306.");
            System.err.println("  2. Database 'cinebook_db' is created using 'database/cinebook.sql'.");
            System.err.println("  3. Credentials in 'db.properties' are correct.");
            System.exit(1);
        }
        System.out.println("CONNECTED (cinebook_db online)\n");

        MovieDAO movieDAO = new MovieDAO();
        ShowDAO showDAO = new ShowDAO();
        CustomerDAO customerDAO = new CustomerDAO();
        BookingDAO bookingDAO = new BookingDAO();

        long timestamp = System.currentTimeMillis();
        int testMovieId = 0;
        int testShowId = 0;
        int testCustomerId = 0;
        String testEmail = "dbtest_" + timestamp + "@cinebook.com";
        String testBookingId = "B_TEST_" + (timestamp % 10000);

        // -------------------------------------------------------------
        // TEST 1: Database Connection
        // -------------------------------------------------------------
        runTest("1. Database Connection via DBConnection.getConnection()", () -> {
            try (Connection conn = DBConnection.getConnection()) {
                assertTrue(conn != null && !conn.isClosed(), "Connection is open and valid");
                assertTrue(conn.getCatalog().equalsIgnoreCase("cinebook_db"), "Connected to cinebook_db catalog");
            }
        });

        // -------------------------------------------------------------
        // TEST 2: Movie Insertion
        // -------------------------------------------------------------
        final Movie testMovie = new Movie("Test Movie " + timestamp, "Action/Sci-Fi", 135, "English", 8.4, 230.0);
        runTest("2. Movie Insertion via MovieDAO.addMovie()", () -> {
            boolean success = movieDAO.addMovie(testMovie);
            assertTrue(success, "addMovie returned true");
            assertTrue(testMovie.getMovieId() > 0, "Movie was assigned an auto-increment primary key ID: " + testMovie.getMovieId());
        });
        testMovieId = testMovie.getMovieId();

        // -------------------------------------------------------------
        // TEST 3: Movie Retrieval by ID
        // -------------------------------------------------------------
        final int finalMovieId = testMovieId;
        runTest("3. Movie Retrieval by ID via MovieDAO.getMovieById()", () -> {
            Movie retrieved = movieDAO.getMovieById(finalMovieId);
            assertTrue(retrieved != null, "Movie record retrieved from database");
            assertTrue(retrieved.getTitle().equals(testMovie.getTitle()), "Movie title matches inserted value");
            assertTrue(retrieved.getRating() == 8.4, "Movie rating matches inserted value");
            assertTrue(retrieved.getTicketPrice() == 230.0, "Movie ticket price matches inserted value");
        });

        // -------------------------------------------------------------
        // TEST 4: Retrieving All Movies
        // -------------------------------------------------------------
        runTest("4. Retrieving All Movies via MovieDAO.getAllMovies()", () -> {
            List<Movie> allMovies = movieDAO.getAllMovies();
            assertTrue(allMovies != null && !allMovies.isEmpty(), "Movie list is not empty");
            boolean found = allMovies.stream().anyMatch(m -> m.getMovieId() == finalMovieId);
            assertTrue(found, "Newly inserted movie is present in the full catalog list");
        });

        // -------------------------------------------------------------
        // TEST 5: Movie Update
        // -------------------------------------------------------------
        runTest("5. Movie Update via MovieDAO.updateMovie()", () -> {
            testMovie.setTitle("Test Movie Updated " + timestamp);
            testMovie.setRating(9.1);
            testMovie.setTicketPrice(260.0);
            boolean updated = movieDAO.updateMovie(testMovie);
            assertTrue(updated, "updateMovie returned true");

            Movie verify = movieDAO.getMovieById(finalMovieId);
            assertTrue(verify.getTitle().equals("Test Movie Updated " + timestamp), "Updated title persisted in MySQL");
            assertTrue(verify.getRating() == 9.1, "Updated rating persisted in MySQL");
            assertTrue(verify.getTicketPrice() == 260.0, "Updated ticket price persisted in MySQL");
        });

        // -------------------------------------------------------------
        // TEST 6: Movie Deletion
        // -------------------------------------------------------------
        runTest("6. Movie Deletion via MovieDAO.deleteMovie()", () -> {
            boolean deleted = movieDAO.deleteMovie(finalMovieId);
            assertTrue(deleted, "deleteMovie returned true");
            Movie verify = movieDAO.getMovieById(finalMovieId);
            assertTrue(verify == null, "Deleted movie record no longer exists in database");
        });

        // -------------------------------------------------------------
        // TEST 7: Show Insertion and Retrieval
        // -------------------------------------------------------------
        final Show testShow = new Show(0, 1, "Interstellar", LocalDate.now().plusDays(3), LocalTime.of(21, 15), 1, 20, 250.0);
        runTest("7. Show Insertion and Retrieval via ShowDAO", () -> {
            boolean added = showDAO.addShow(testShow);
            assertTrue(added, "addShow returned true");
            assertTrue(testShow.getShowId() > 0, "Show was assigned an auto-increment ID: " + testShow.getShowId());

            Show retrieved = showDAO.getShowById(testShow.getShowId());
            assertTrue(retrieved != null, "Show retrieved by ID");
            assertTrue(retrieved.getMovieId() == 1, "Show movie_id matches");
            assertTrue(retrieved.getScreenNumber() == 1, "Show screen number matches");
            assertTrue(retrieved.getMovieTitle() != null && !retrieved.getMovieTitle().isEmpty(), "SQL JOIN populated movie title: " + retrieved.getMovieTitle());
        });
        testShowId = testShow.getShowId();

        // -------------------------------------------------------------
        // TEST 8: Customer Insertion and Retrieval
        // -------------------------------------------------------------
        final Customer testCustomer = new Customer("Test Customer " + timestamp, testEmail, "testSecurePassword123");
        runTest("8. Customer Insertion & Retrieval via CustomerDAO", () -> {
            boolean added = customerDAO.addCustomer(testCustomer);
            assertTrue(added, "addCustomer returned true");
            assertTrue(testCustomer.getUserId() > 0, "Customer assigned auto-increment user_id: " + testCustomer.getUserId());

            // Verify password was hashed (never plaintext)
            assertTrue(testCustomer.getPasswordHash().length() == 64, "Password stored as 64-char SHA-256 hash");
            assertFalse(testCustomer.getPasswordHash().equals("testSecurePassword123"), "Plaintext password never stored");

            Customer byEmail = customerDAO.getCustomerByEmail(testEmail);
            assertTrue(byEmail != null, "Customer retrieved by email");
            assertTrue(byEmail.getName().equals(testCustomer.getName()), "Customer name matches");
        });
        testCustomerId = testCustomer.getUserId();

        // -------------------------------------------------------------
        // TEST 9: Foreign-Key Constraint Enforcement
        // -------------------------------------------------------------
        runTest("9. Foreign-Key Constraint Enforcement (Invalid movie_id in shows)", () -> {
            Show invalidShow = new Show(0, 999999, "Nonexistent Movie", LocalDate.now(), LocalTime.of(12, 0), 1, 20, 200.0);
            try {
                showDAO.addShow(invalidShow);
                throw new AssertionError("Database should have rejected show with non-existent movie_id 999999");
            } catch (SQLException expected) {
                // Expected MySQL error 1452: Cannot add or update a child row: a foreign key constraint fails
                assertTrue(expected.getMessage().toLowerCase().contains("foreign key") || expected.getErrorCode() == 1452,
                        "MySQL foreign key constraint fk_shows_movie properly rejected orphaned show record");
            }
        });

        // -------------------------------------------------------------
        // TEST 10: Unique Email Constraint Enforcement
        // -------------------------------------------------------------
        runTest("10. Unique Email Constraint Enforcement (Duplicate customer email)", () -> {
            Customer duplicate = new Customer("Duplicate Person", testEmail, "anotherPass");
            try {
                customerDAO.addCustomer(duplicate);
                throw new AssertionError("Database should have rejected duplicate email: " + testEmail);
            } catch (SQLException expected) {
                // Expected MySQL error 1062: Duplicate entry for key 'users.email'
                assertTrue(expected.getErrorCode() == 1062 || expected.getMessage().toLowerCase().contains("duplicate"),
                        "MySQL unique constraint properly rejected duplicate email registration");
            }
        });

        // -------------------------------------------------------------
        // TEST 11: Unique Seat Constraint Enforcement
        // -------------------------------------------------------------
        final String fBookingId = testBookingId;
        final int fShowId = testShowId;
        final int fCustomerId = testCustomerId;
        runTest("11. Unique Seat Constraint Enforcement (Duplicate seat reservation on same show)", () -> {
            // Step 1: Create a temporary booking header
            Booking testBooking = new Booking(fBookingId, fCustomerId, fShowId, 500.0, null, "CONFIRMED");
            boolean bCreated = bookingDAO.createBooking(testBooking, Collections.singletonList("D5"));
            assertTrue(bCreated, "Booking header and initial seat D5 inserted");

            // Step 2: Attempt to insert the EXACT SAME seat D5 for the same show under another booking
            BookingSeat duplicateSeat = new BookingSeat(fBookingId, fShowId, "D5");
            try {
                bookingDAO.addBookingSeat(duplicateSeat);
                throw new AssertionError("Database should have rejected duplicate reservation for seat D5 on show " + fShowId);
            } catch (SQLException expected) {
                // Expected MySQL error 1062: Duplicate entry 'show_id-D5' for key 'uk_show_seat'
                assertTrue(expected.getErrorCode() == 1062 || expected.getMessage().toLowerCase().contains("duplicate"),
                        "MySQL constraint uk_show_seat properly prevented double-booking of seat D5");
            }
        });

        // -------------------------------------------------------------
        // Cleanup Test Artifacts
        // -------------------------------------------------------------
        System.out.print("\n[CLEANUP] Cleaning temporary test records ... ");
        try (Connection conn = DBConnection.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM bookings WHERE booking_id = ?")) {
                ps.setString(1, testBookingId);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM shows WHERE show_id = ?")) {
                ps.setInt(1, testShowId);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM users WHERE user_id = ?")) {
                ps.setInt(1, testCustomerId);
                ps.executeUpdate();
            }
            System.out.println("DONE.");
        } catch (SQLException e) {
            System.out.println("Warning: Cleanup exception: " + e.getMessage());
        }

        // -------------------------------------------------------------
        // Final Results Summary
        // -------------------------------------------------------------
        System.out.println("\n=======================================================================");
        System.out.printf("  TOTAL DATABASE SCENARIOS TESTED : %d%n", totalTests);
        System.out.printf("  SCENARIOS PASSED                : %d%n", passedTests);
        System.out.printf("  SCENARIOS FAILED                : %d%n", (totalTests - passedTests));
        if (passedTests == totalTests) {
            System.out.println("  PHASE 3 DATABASE STATUS         : ALL 11 DATABASE TESTS PASSED! [100%]");
        } else {
            System.out.println("  PHASE 3 DATABASE STATUS         : SOME TESTS FAILED. CHECK LOGS.");
        }
        System.out.println("=======================================================================");
    }

    private static void runTest(String testName, TestRunnable test) {
        totalTests++;
        System.out.print("[TEST " + testName + "] ... ");
        try {
            test.run();
            passedTests++;
            System.out.println("PASSED");
        } catch (Throwable t) {
            System.out.println("FAILED -> " + t.getMessage());
            t.printStackTrace(System.out);
        }
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError("Assertion Failed: " + message);
        }
    }

    private static void assertFalse(boolean condition, String message) {
        if (condition) {
            throw new AssertionError("Assertion Failed: " + message);
        }
    }

    @FunctionalInterface
    interface TestRunnable {
        void run() throws Throwable;
    }
}
