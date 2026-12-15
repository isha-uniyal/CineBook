package test;

import database.CustomerDAO;
import database.DBConnection;
import database.MovieDAO;
import database.ShowDAO;
import model.Admin;
import model.Booking;
import model.BookingSeat;
import model.Customer;
import model.Movie;
import model.Show;
import model.User;
import service.CustomerService;
import service.MovieService;
import service.ShowService;
import util.MovieComparators;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Comprehensive integration test suite for CineBook Phase 4:
 * Movie Management, Show Management, and Customer Workflows.
 * 
 * Verifies 27 distinct test scenarios covering:
 * - Scenarios 1-9: Movie Management (CRUD, validations, filtering, search, sorting)
 * - Scenarios 10-16: Show Management (CRUD, validations, screen overlap conflict detection)
 * - Scenarios 17-24: Customer Workflows (Registration, password hashing, authentication, RBAC)
 * - Scenarios 25-27: Phase 2 and Phase 3 Regressions (Models, DB constraints, Booking integrity)
 */
public class Phase4Test {
    private static int totalTests = 0;
    private static int passedTests = 0;

    public static void main(String[] args) {
        System.out.println("=======================================================================");
        System.out.println("          CINEBOOK - PHASE 4: FULL WORKFLOW INTEGRATION TESTS          ");
        System.out.println("=======================================================================\n");

        // Verify Pre-flight DB Connection
        System.out.print("[PRE-FLIGHT] Checking MySQL Database Connectivity ... ");
        if (!DBConnection.testConnection()) {
            System.out.println("FAILED!");
            System.err.println("[BLOCKER] Cannot connect to cinebook_db on MySQL server.");
            System.exit(1);
        }
        System.out.println("CONNECTED (cinebook_db ready)\n");

        MovieService movieService = new MovieService();
        ShowService showService = new ShowService();
        CustomerService customerService = new CustomerService();

        MovieDAO movieDAO = new MovieDAO();
        ShowDAO showDAO = new ShowDAO();
        CustomerDAO customerDAO = new CustomerDAO();

        long timestamp = System.currentTimeMillis();
        int testMovieId = 0;
        int testShowId = 0;
        int testCustomerId = 0;

        String testCustomerEmail = "p4_cust_" + timestamp + "@cinebook.com";
        String testDuplicateEmail = "p4_dup_" + timestamp + "@cinebook.com";

        // =====================================================================
        // SECTION 1: MOVIE MANAGEMENT (TESTS 1 - 9)
        // =====================================================================
        System.out.println("--- SECTION 1: MOVIE MANAGEMENT (TESTS 1 - 9) ---");

        // TEST 1: Add movie with valid data
        final Movie validMovie = new Movie("P4 Test Dune " + timestamp, "Sci-Fi / Adventure", 166, "English", 8.6, 260.0);
        runTest("1. Add Movie with Valid Data (MovieService.addMovie)", () -> {
            boolean success = movieService.addMovie(validMovie);
            assertTrue(success, "MovieService.addMovie returned true");
            assertTrue(validMovie.getMovieId() > 0, "Movie assigned auto-increment ID: " + validMovie.getMovieId());
        });
        testMovieId = validMovie.getMovieId();
        final int fMovieId = testMovieId;

        // TEST 2: Reject movie with invalid data
        runTest("2. Reject Movie with Invalid Data (Business Constraint Validations)", () -> {
            // Empty title
            assertThrows(IllegalArgumentException.class, () ->
                    movieService.addMovie(new Movie("", "Action", 120, "English", 8.0, 200.0)),
                    "Rejected empty title");

            // Negative duration
            assertThrows(IllegalArgumentException.class, () ->
                    movieService.addMovie(new Movie("Bad Movie", "Action", -10, "English", 8.0, 200.0)),
                    "Rejected negative duration");

            // Rating > 10.0
            assertThrows(IllegalArgumentException.class, () ->
                    movieService.addMovie(new Movie("Bad Movie", "Action", 120, "English", 11.5, 200.0)),
                    "Rejected rating > 10.0");

            // Ticket price <= 0.0
            assertThrows(IllegalArgumentException.class, () ->
                    movieService.addMovie(new Movie("Bad Movie", "Action", 120, "English", 8.0, 0.0)),
                    "Rejected non-positive price");
        });

        // TEST 3: Retrieve movie by ID
        runTest("3. Retrieve Movie by ID (MovieService.getMovieById)", () -> {
            Movie fetched = movieService.getMovieById(fMovieId);
            assertTrue(fetched != null, "Movie record retrieved");
            assertTrue(fetched.getTitle().equals(validMovie.getTitle()), "Title matches");
            assertTrue(fetched.getDuration() == 166, "Duration matches");
            assertTrue(fetched.getRating() == 8.6, "Rating matches");
            assertTrue(fetched.getTicketPrice() == 260.0, "Price matches");
        });

        // TEST 4: Retrieve all movies
        runTest("4. Retrieve All Movies (MovieService.getAllMovies)", () -> {
            List<Movie> all = movieService.getAllMovies();
            assertTrue(all != null && !all.isEmpty(), "Catalog list is non-empty");
            boolean found = all.stream().anyMatch(m -> m.getMovieId() == fMovieId);
            assertTrue(found, "Newly added test movie exists in catalog");
        });

        // TEST 5: Search movies by title (exact and partial match)
        runTest("5. Search Movies by Title (MovieService.searchMoviesByTitle)", () -> {
            List<Movie> results = movieService.searchMoviesByTitle("dune");
            assertTrue(results != null && !results.isEmpty(), "Search returned results for 'dune'");
            boolean found = results.stream().anyMatch(m -> m.getMovieId() == fMovieId);
            assertTrue(found, "Test movie found in search results");
        });

        // TEST 6: Filter movies by genre
        runTest("6. Filter Movies by Genre (MovieService.getMoviesByGenre)", () -> {
            List<Movie> sciFiMovies = movieService.getMoviesByGenre("Sci-Fi");
            assertTrue(sciFiMovies != null && !sciFiMovies.isEmpty(), "Genre filter returned results for 'Sci-Fi'");
            boolean found = sciFiMovies.stream().anyMatch(m -> m.getMovieId() == fMovieId);
            assertTrue(found, "Test movie found in genre filter results");
        });

        // TEST 7: Update movie details
        runTest("7. Update Movie Details (MovieService.updateMovie)", () -> {
            Movie toUpdate = movieService.getMovieById(fMovieId);
            toUpdate.setTitle("P4 Dune Part Two " + timestamp);
            toUpdate.setRating(9.1);
            toUpdate.setTicketPrice(290.0);

            boolean updated = movieService.updateMovie(toUpdate);
            assertTrue(updated, "MovieService.updateMovie returned true");

            Movie verified = movieService.getMovieById(fMovieId);
            assertTrue(verified.getTitle().equals("P4 Dune Part Two " + timestamp), "Updated title verified");
            assertTrue(verified.getRating() == 9.1, "Updated rating verified");
            assertTrue(verified.getTicketPrice() == 290.0, "Updated price verified");
        });

        // TEST 8: Delete movie
        runTest("8. Delete Movie (MovieService.deleteMovie)", () -> {
            Movie tempMovie = new Movie("Temp Deletable Movie", "Drama", 90, "English", 6.5, 150.0);
            movieService.addMovie(tempMovie);
            int tempId = tempMovie.getMovieId();

            boolean deleted = movieService.deleteMovie(tempId);
            assertTrue(deleted, "deleteMovie returned true");
            Movie verify = movieService.getMovieById(tempId);
            assertTrue(verify == null, "Deleted movie no longer exists in database");
        });

        // TEST 9: Sorting movies (Comparable vs MovieComparators)
        runTest("9. Movie Sorting Strategies (Comparable & MovieComparators)", () -> {
            List<Movie> testList = new ArrayList<>();
            testList.add(new Movie(1, "Zootopia", "Animation", 108, "English", 8.0, 180.0));
            testList.add(new Movie(2, "Avengers", "Action", 143, "English", 8.4, 300.0));
            testList.add(new Movie(3, "Batman", "Action", 152, "English", 9.0, 250.0));
            testList.add(new Movie(4, "Cars", "Animation", 117, "English", 7.2, 120.0));

            // Comparable natural sort (by title A-Z)
            List<Movie> titleSorted = movieService.sortMoviesByTitle(testList);
            assertTrue(titleSorted.get(0).getTitle().equals("Avengers"), "Natural sort 1st: Avengers");
            assertTrue(titleSorted.get(3).getTitle().equals("Zootopia"), "Natural sort 4th: Zootopia");

            // BY_RATING (highest first)
            List<Movie> ratingSorted = movieService.sortMoviesByRating(testList);
            assertTrue(ratingSorted.get(0).getRating() == 9.0, "Rating sort 1st: Batman (9.0)");
            assertTrue(ratingSorted.get(3).getRating() == 7.2, "Rating sort 4th: Cars (7.2)");

            // BY_PRICE (cheapest first)
            List<Movie> priceSorted = movieService.sortMoviesByPrice(testList);
            assertTrue(priceSorted.get(0).getTicketPrice() == 120.0, "Price sort 1st: Cars (Rs. 120)");
            assertTrue(priceSorted.get(3).getTicketPrice() == 300.0, "Price sort 4th: Avengers (Rs. 300)");

            // BY_DURATION (shortest first)
            List<Movie> durationSorted = movieService.sortMoviesByDuration(testList);
            assertTrue(durationSorted.get(0).getDuration() == 108, "Duration sort 1st: Zootopia (108 mins)");
            assertTrue(durationSorted.get(3).getDuration() == 152, "Duration sort 4th: Batman (152 mins)");
        });

        // =====================================================================
        // SECTION 2: SHOW MANAGEMENT (TESTS 10 - 16)
        // =====================================================================
        System.out.println("\n--- SECTION 2: SHOW MANAGEMENT (TESTS 10 - 16) ---");

        // TEST 10: Add show with valid parameters
        LocalDate futureDate = LocalDate.now().plusDays(7);
        LocalTime showTime1 = LocalTime.of(10, 0); // 10:00 AM on Screen 4
        final Show validShow = new Show(0, fMovieId, validMovie.getTitle(), futureDate, showTime1, 4, 20, 260.0);
        runTest("10. Add Show with Valid Parameters (ShowService.addShow)", () -> {
            boolean success = showService.addShow(validShow);
            assertTrue(success, "ShowService.addShow returned true");
            assertTrue(validShow.getShowId() > 0, "Show assigned auto-increment ID: " + validShow.getShowId());
        });
        testShowId = validShow.getShowId();
        final int fShowId = testShowId;

        // TEST 11: Reject show for non-existent movie ID
        runTest("11. Reject Show for Non-existent Movie ID", () -> {
            Show orphanShow = new Show(0, 999999, "Unknown", futureDate, LocalTime.of(14, 0), 4, 20, 200.0);
            assertThrows(IllegalArgumentException.class, () ->
                    showService.addShow(orphanShow),
                    "ShowService rejected show with non-existent movie_id 999999");
        });

        // TEST 12: Reject show with past date/time
        runTest("12. Reject Show with Past Date/Time", () -> {
            LocalDate pastDate = LocalDate.now().minusDays(2);
            Show pastShow = new Show(0, fMovieId, validMovie.getTitle(), pastDate, LocalTime.of(14, 0), 4, 20, 200.0);
            assertThrows(IllegalArgumentException.class, () ->
                    showService.addShow(pastShow),
                    "ShowService rejected past date show");
        });

        // TEST 13: Screen schedule overlap detection
        // validShow on Screen 4 is at 10:00 AM, movie duration = 166 mins (runs 10:00 to 12:46)
        runTest("13. Screen Schedule Overlap Conflict Detection", () -> {
            // Attempting to schedule another show on Screen 4 at 11:30 AM (overlaps with 10:00 - 12:46)
            Show conflictingShow = new Show(0, fMovieId, validMovie.getTitle(), futureDate, LocalTime.of(11, 30), 4, 20, 260.0);
            assertThrows(IllegalArgumentException.class, () ->
                    showService.addShow(conflictingShow),
                    "ShowService rejected conflicting show overlapping on Screen 4");

            // Scheduling non-overlapping show at 13:00 (1:00 PM) on Screen 4 should succeed
            Show nonConflictingShow = new Show(0, fMovieId, validMovie.getTitle(), futureDate, LocalTime.of(13, 0), 4, 20, 260.0);
            boolean added = showService.addShow(nonConflictingShow);
            assertTrue(added, "ShowService accepted non-overlapping show scheduled after prior screening finished");

            // Clean up nonConflictingShow
            showService.deleteShow(nonConflictingShow.getShowId());
        });

        // TEST 14: Retrieve show by ID
        runTest("14. Retrieve Show by ID (ShowService.getShowById)", () -> {
            Show fetched = showService.getShowById(fShowId);
            assertTrue(fetched != null, "Show retrieved by ID");
            assertTrue(fetched.getMovieId() == fMovieId, "Movie ID matches");
            assertTrue(fetched.getScreenNumber() == 4, "Screen number matches");
            assertTrue(fetched.getShowDate().equals(futureDate), "Show date matches");
            assertTrue(fetched.getShowTime().equals(showTime1), "Show time matches");
            assertTrue(fetched.getMovieTitle() != null && !fetched.getMovieTitle().isEmpty(),
                    "Movie title populated via SQL JOIN: " + fetched.getMovieTitle());
        });

        // TEST 15: Retrieve shows by movie ID
        runTest("15. Retrieve Shows by Movie ID (ShowService.getShowsByMovieId)", () -> {
            List<Show> movieShows = showService.getShowsByMovieId(fMovieId);
            assertTrue(movieShows != null && !movieShows.isEmpty(), "Shows found for movie #" + fMovieId);
            boolean found = movieShows.stream().anyMatch(s -> s.getShowId() == fShowId);
            assertTrue(found, "Test show exists in movie's show schedule list");
        });

        // TEST 16: Retrieve shows by date
        runTest("16. Retrieve Shows by Date (ShowService.getShowsByDate)", () -> {
            List<Show> dateShows = showService.getShowsByDate(futureDate);
            assertTrue(dateShows != null && !dateShows.isEmpty(), "Shows found for future date " + futureDate);
            boolean found = dateShows.stream().anyMatch(s -> s.getShowId() == fShowId);
            assertTrue(found, "Test show exists in date's show schedule list");
        });

        // =====================================================================
        // SECTION 3: CUSTOMER WORKFLOWS (TESTS 17 - 24)
        // =====================================================================
        System.out.println("\n--- SECTION 3: CUSTOMER WORKFLOWS & RBAC (TESTS 17 - 24) ---");

        // TEST 17: Customer registration with valid inputs
        final Customer registeredCustomer = new Customer();
        runTest("17. Customer Registration with Valid Inputs (CustomerService.registerCustomer)", () -> {
            Customer c = customerService.registerCustomer(
                    "P4 Test User", testCustomerEmail, "secretPass123", "secretPass123");
            assertTrue(c != null, "Customer registered successfully");
            assertTrue(c.getUserId() > 0, "Customer assigned auto-increment user_id: " + c.getUserId());
            assertTrue(c.getPasswordHash().length() == 64, "Password stored as 64-char SHA-256 hash");
            assertFalse(c.getPasswordHash().equals("secretPass123"), "Plaintext password never stored");
            registeredCustomer.setUserId(c.getUserId());
        });
        testCustomerId = registeredCustomer.getUserId();
        final int fCustId = testCustomerId;

        // TEST 18: Reject registration with duplicate email
        runTest("18. Reject Registration with Duplicate Email", () -> {
            assertThrows(IllegalArgumentException.class, () ->
                    customerService.registerCustomer("Duplicate Person", testCustomerEmail, "pass123", "pass123"),
                    "Rejected duplicate email registration");
        });

        // TEST 19: Reject registration with invalid email format
        runTest("19. Reject Registration with Invalid Email Format", () -> {
            assertThrows(IllegalArgumentException.class, () ->
                    customerService.registerCustomer("Invalid Email Guy", "not-an-email", "pass123", "pass123"),
                    "Rejected malformed email");
        });

        // TEST 20: Reject registration with mismatched or short password
        runTest("20. Reject Registration with Mismatched or Short Password", () -> {
            // Mismatched passwords
            assertThrows(IllegalArgumentException.class, () ->
                    customerService.registerCustomer("Mismatch Guy", "mismatch@cinebook.com", "pass123", "pass456"),
                    "Rejected mismatched passwords");

            // Password too short (< 4 chars)
            assertThrows(IllegalArgumentException.class, () ->
                    customerService.registerCustomer("Short Guy", "short@cinebook.com", "12", "12"),
                    "Rejected short password");
        });

        // TEST 21: Customer login success with correct credentials
        runTest("21. Customer Login Success with Correct Credentials", () -> {
            Customer loggedIn = customerService.loginCustomer(testCustomerEmail, "secretPass123");
            assertTrue(loggedIn != null, "Customer logged in successfully");
            assertTrue(loggedIn.getUserId() == fCustId, "Logged in customer ID matches registered ID");
            assertTrue(loggedIn.getEmail().equalsIgnoreCase(testCustomerEmail), "Customer email matches");
        });

        // TEST 22: Customer login failure with wrong password
        runTest("22. Customer Login Failure with Incorrect Password", () -> {
            Customer failed = customerService.loginCustomer(testCustomerEmail, "wrongPassword!");
            assertTrue(failed == null, "loginCustomer returned null on bad password");
        });

        // TEST 23: Customer login failure with non-existent email
        runTest("23. Customer Login Failure with Non-existent Email", () -> {
            Customer failed = customerService.loginCustomer("nonexistent_" + timestamp + "@cinebook.com", "anyPass");
            assertTrue(failed == null, "loginCustomer returned null on unregistered email");
        });

        // TEST 24: Role-Based Access Control (RBAC)
        runTest("24. Role-Based Access Control (RBAC) Enforcement", () -> {
            // Admin login with seeded admin credentials
            Admin admin = customerService.loginAdmin("admin@cinebook.com", "admin123");
            assertTrue(admin != null, "Admin login succeeded with admin credentials");
            assertTrue("ADMIN".equalsIgnoreCase(admin.getRole()), "Admin entity has role 'ADMIN'");

            // Attempting to log into Admin Portal using Customer credentials -> must be denied!
            assertThrows(SecurityException.class, () ->
                    customerService.loginAdmin(testCustomerEmail, "secretPass123"),
                    "Customer account rejected from Admin login with SecurityException");

            // Attempting to log into Customer Portal using Admin credentials -> must be denied!
            assertThrows(SecurityException.class, () ->
                    customerService.loginCustomer("admin@cinebook.com", "admin123"),
                    "Admin account rejected from Customer login with SecurityException");
        });

        // =====================================================================
        // SECTION 4: REGRESSION TESTS (TESTS 25 - 27)
        // =====================================================================
        System.out.println("\n--- SECTION 4: REGRESSION VERIFICATION (TESTS 25 - 27) ---");

        // TEST 25: Phase 2 Model validations & polymorphism regression
        runTest("25. Phase 2 Model Validations and Polymorphism Regression", () -> {
            User customerUser = new Customer("Poly Customer", "poly@cinebook.com", "hash123");
            User adminUser = new Admin("Poly Admin", "admin@cinebook.com", "hash123", "Security", 1);

            // Dynamic method dispatch
            assertTrue(customerUser.getRoleDisplayName().equals("CineBook Customer"), "Customer polymorphism");
            assertTrue(adminUser.getRoleDisplayName().equals("System Administrator"), "Admin polymorphism");

            // Interface Displayable
            assertTrue(customerUser.getDisplayDetails().contains("Poly Customer"), "Customer display details");
            assertTrue(adminUser.getDisplayDetails().contains("Security"), "Admin display details");
        });

        // TEST 26: Phase 3 Database connection & unique seat constraint regression
        runTest("26. Phase 3 Database Constraints Regression (Unique Seat)", () -> {
            assertTrue(DBConnection.testConnection(), "Database connection pool healthy");

            // Verify unique seat constraint uk_show_seat in database
            // Insert duplicate seat on Show 1 (already has A1)
            String sql = "INSERT INTO booking_seats (booking_id, show_id, seat_number) VALUES ('B1001', 1, 'A1')";
            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.executeUpdate();
                throw new AssertionError("Database should have rejected duplicate seat A1 on show 1");
            } catch (SQLException expected) {
                assertTrue(expected.getErrorCode() == 1062 || expected.getMessage().toLowerCase().contains("duplicate"),
                        "MySQL error 1062 unique constraint uk_show_seat preserved");
            }
        });

        // TEST 27: Relational safety & Booking/Seat model integrity regression
        runTest("27. Booking and BookingSeat Model & Cascade Safety Regression", () -> {
            Booking booking = new Booking("B_REG_TEST", fCustId, fShowId, 520.0, null, "CONFIRMED");
            BookingSeat seat1 = new BookingSeat(1, "B_REG_TEST", fShowId, "C1");
            BookingSeat seat2 = new BookingSeat(2, "B_REG_TEST", fShowId, "C2");

            booking.addSeatNumber("C1");
            booking.addSeatNumber("C2");

            assertTrue(booking.getSeatNumbers().size() == 2, "Booking has 2 seats");
            assertTrue(booking.getSeatsCommaSeparated().equals("C1, C2"), "Formatted seat codes match");
            assertTrue(seat1.getSeatNumber().equals("C1"), "BookingSeat 1 matches");
            assertTrue(seat2.getSeatNumber().equals("C2"), "BookingSeat 2 matches");

            // Verify MovieService prevents deleting movie with active bookings
            // Movie 1 has active bookings (show 1 has B1001)
            boolean canDeleteMovie1 = movieService.deleteMovie(1);
            assertFalse(canDeleteMovie1, "MovieService safely prevented deleting movie #1 which has active bookings");
        });

        // =====================================================================
        // CLEANUP TEMPORARY TEST DATA
        // =====================================================================
        System.out.print("\n[CLEANUP] Cleaning temporary test records ... ");
        try (Connection conn = DBConnection.getConnection()) {
            // Delete test show
            if (fShowId > 0) {
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM shows WHERE show_id = ?")) {
                    ps.setInt(1, fShowId);
                    ps.executeUpdate();
                }
            }
            // Delete test movie
            if (fMovieId > 0) {
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM movies WHERE movie_id = ?")) {
                    ps.setInt(1, fMovieId);
                    ps.executeUpdate();
                }
            }
            // Delete test customer
            if (fCustId > 0) {
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM users WHERE user_id = ?")) {
                    ps.setInt(1, fCustId);
                    ps.executeUpdate();
                }
            }
            System.out.println("DONE.");
        } catch (SQLException e) {
            System.out.println("FAILED: " + e.getMessage());
        }

        // =====================================================================
        // FINAL SUMMARY
        // =====================================================================
        System.out.println("\n=======================================================================");
        System.out.println("  TOTAL PHASE 4 WORKFLOW SCENARIOS TESTED : " + totalTests);
        System.out.println("  SCENARIOS PASSED                        : " + passedTests);
        System.out.println("  SCENARIOS FAILED                        : " + (totalTests - passedTests));
        if (passedTests == totalTests) {
            System.out.println("  PHASE 4 WORKFLOW STATUS                 : ALL 27 TESTS PASSED! [100%]");
        } else {
            System.out.println("  PHASE 4 WORKFLOW STATUS                 : SOME TESTS FAILED!");
        }
        System.out.println("=======================================================================");
    }

    private static void runTest(String testName, RunnableTest test) {
        totalTests++;
        System.out.print("[TEST " + testName + "] ... ");
        try {
            test.run();
            passedTests++;
            System.out.println("PASSED");
        } catch (Throwable t) {
            System.out.println("FAILED!");
            System.err.println("  -> Error: " + t.getMessage());
            t.printStackTrace(System.err);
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

    private static <T extends Throwable> void assertThrows(Class<T> expectedType, RunnableTest executable, String message) {
        try {
            executable.run();
            throw new AssertionError("Expected exception " + expectedType.getName() + " was not thrown for: " + message);
        } catch (Throwable actual) {
            if (!expectedType.isInstance(actual)) {
                throw new AssertionError("Expected exception of type " + expectedType.getName() +
                        " but caught " + actual.getClass().getName() + " (" + actual.getMessage() + ")");
            }
        }
    }

    @FunctionalInterface
    private interface RunnableTest {
        void run() throws Throwable;
    }
}
