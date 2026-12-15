package test;

import database.*;
import model.*;
import service.BookingService;
import service.CustomerService;
import service.MovieService;
import service.SeatService;
import service.ShowService;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

/**
 * Comprehensive integration test suite for CineBook Phase 5:
 * Seat Selection, 2D Matrix Rendering, and Movie Ticket Booking Transactions.
 * 
 * Verifies 30 distinct test scenarios covering:
 * - Scenarios 1-7: Seat Layout & 2D Matrix Tests
 * - Scenarios 8-18: Booking Business Logic & Pricing Tests
 * - Scenarios 19-25: JDBC Transaction Management & ACID Concurrency Tests
 * - Scenarios 26-30: Multi-Phase Regressions & Workflow Integrity
 */
public class Phase5Test {
    private static int totalTests = 0;
    private static int passedTests = 0;

    public static void main(String[] args) {
        System.out.println("=======================================================================");
        System.out.println("          CINEBOOK - PHASE 5: SEAT SELECTION & BOOKING TESTS           ");
        System.out.println("=======================================================================\n");

        // Verify Pre-flight DB Connection
        System.out.print("[PRE-FLIGHT] Checking MySQL Database Connectivity ... ");
        if (!DBConnection.testConnection()) {
            System.out.println("FAILED!");
            System.err.println("[BLOCKER] Cannot connect to cinebook_db on MySQL server.");
            System.exit(1);
        }
        System.out.println("CONNECTED (cinebook_db ready)\n");

        SeatService seatService = new SeatService();
        BookingService bookingService = new BookingService();
        MovieService movieService = new MovieService();
        ShowService showService = new ShowService();
        CustomerService customerService = new CustomerService();

        BookingDAO bookingDAO = new BookingDAO();
        ShowDAO showDAO = new ShowDAO();
        MovieDAO movieDAO = new MovieDAO();
        CustomerDAO customerDAO = new CustomerDAO();

        long timestamp = System.currentTimeMillis();
        int testMovieId = 0;
        int testShowId = 0;
        int testCustomerId1 = 0;
        int testCustomerId2 = 0;
        String testCustEmail1 = "p5_user1_" + timestamp + "@cinebook.com";
        String testCustEmail2 = "p5_user2_" + timestamp + "@cinebook.com";
        List<String> createdBookingIds = new ArrayList<>();

        // Create prerequisites: Movie, Show, and two Customers for concurrency tests
        try {
            Movie movie = new Movie("P5 Test Inception " + timestamp, "Sci-Fi", 148, "English", 8.8, 250.0);
            movieService.addMovie(movie);
            testMovieId = movie.getMovieId();

            LocalDate futureDate = LocalDate.now().plusDays(10);
            Show show = new Show(0, testMovieId, movie.getTitle(), futureDate, LocalTime.of(18, 30), 1, 20, 250.0);
            showService.addShow(show);
            testShowId = show.getShowId();

            Customer c1 = customerService.registerCustomer("P5 Customer One", testCustEmail1, "pass123", "pass123");
            testCustomerId1 = c1.getUserId();

            Customer c2 = customerService.registerCustomer("P5 Customer Two", testCustEmail2, "pass456", "pass456");
            testCustomerId2 = c2.getUserId();
        } catch (Exception e) {
            System.err.println("[BLOCKER] Failed to create prerequisites: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }

        final int fMovieId = testMovieId;
        final int fShowId = testShowId;
        final int fCustId1 = testCustomerId1;
        final int fCustId2 = testCustomerId2;

        // =====================================================================
        // SECTION 1: SEAT LAYOUT & 2D MATRIX TESTS (TESTS 1 - 7)
        // =====================================================================
        System.out.println("--- SECTION 1: SEAT LAYOUT & 2D MATRIX TESTS (TESTS 1 - 7) ---");

        // TEST 1: Generate 20-seat layout
        runTest("1. Generate 20-Seat Layout (4 rows x 5 columns)", () -> {
            String[][] matrix = seatService.buildSeatMatrix(20);
            assertTrue(matrix.length == 4, "Matrix has 4 rows (A-D)");
            assertTrue(matrix[0].length == 5, "Matrix has 5 columns (1-5)");
            assertTrue(matrix[0][0].equals("A1"), "First seat is A1");
            assertTrue(matrix[3][4].equals("D5"), "Last seat is D5");

            List<String> validCodes = seatService.getAllValidSeatCodes(20);
            assertTrue(validCodes.size() == 20, "20 total valid seat identifiers");
            assertTrue(validCodes.contains("A1") && validCodes.contains("D5"), "Contains boundary seats A1 and D5");
        });

        // TEST 2: Generate capacity not divisible by 5 (e.g. 22 seats)
        runTest("2. Generate Non-multiple Capacity (22 Seats -> 5 rows, trailing nulls)", () -> {
            String[][] matrix22 = seatService.buildSeatMatrix(22);
            assertTrue(matrix22.length == 5, "22 seats requires 5 rows (ceiling(22/5) = 5)");
            assertTrue(matrix22[4][0].equals("E1"), "Row E has E1");
            assertTrue(matrix22[4][1].equals("E2"), "Row E has E2");
            assertTrue(matrix22[4][2] == null, "Row E col 3 is null (unused)");
            assertTrue(matrix22[4][3] == null, "Row E col 4 is null (unused)");
            assertTrue(matrix22[4][4] == null, "Row E col 5 is null (unused)");

            List<String> validCodes = seatService.getAllValidSeatCodes(22);
            assertTrue(validCodes.size() == 22, "Exactly 22 valid seat identifiers generated");
            assertTrue(validCodes.contains("E1") && validCodes.contains("E2"), "Contains valid row E seats");
            assertFalse(validCodes.contains("E3"), "Does not contain non-existent seat E3");
        });

        // TEST 3: Validate valid seat identifier
        runTest("3. Validate Valid Seat Identifier (isValidSeatCode)", () -> {
            assertTrue(seatService.isValidSeatCode("A1", 20), "A1 is valid for capacity 20");
            assertTrue(seatService.isValidSeatCode("B3", 20), "B3 is valid for capacity 20");
            assertTrue(seatService.isValidSeatCode("d5", 20), "d5 (lowercase) is valid for capacity 20");
            assertTrue(seatService.isValidSeatCode("E2", 22), "E2 is valid for capacity 22");
        });

        // TEST 4: Reject invalid seat identifier
        runTest("4. Reject Malformed Seat Identifier", () -> {
            assertFalse(seatService.isValidSeatCode("1A", 20), "Rejected 1A (reversed)");
            assertFalse(seatService.isValidSeatCode("INVALID", 20), "Rejected 'INVALID'");
            assertFalse(seatService.isValidSeatCode("", 20), "Rejected empty string");
            assertFalse(seatService.isValidSeatCode(null, 20), "Rejected null");
            assertFalse(seatService.isValidSeatCode("A0", 20), "Rejected A0 (column 0 does not exist)");
        });

        // TEST 5: Reject out-of-range seat
        runTest("5. Reject Out-of-Range Seat Identifier", () -> {
            assertFalse(seatService.isValidSeatCode("E1", 20), "Rejected E1 for capacity 20 (only rows A-D exist)");
            assertFalse(seatService.isValidSeatCode("D6", 20), "Rejected D6 for capacity 20 (only columns 1-5 exist)");
            assertFalse(seatService.isValidSeatCode("E3", 22), "Rejected E3 for capacity 22 (only E1 and E2 exist)");
        });

        // TEST 6: Reject duplicate selections in request
        runTest("6. Reject Duplicate Selections in Request (parseAndValidateSeats)", () -> {
            Set<String> emptyBooked = new HashSet<>();
            assertThrows(IllegalArgumentException.class, () ->
                    seatService.parseAndValidateSeats("A1, B2, A1", 20, emptyBooked),
                    "Rejected duplicate seat 'A1' in selection");
        });

        // TEST 7: Display and reject booked seats correctly
        runTest("7. Display & Reject Already-Booked Seats (parseAndValidateSeats)", () -> {
            Set<String> booked = new HashSet<>(Arrays.asList("A1", "B2"));
            assertThrows(IllegalArgumentException.class, () ->
                    seatService.parseAndValidateSeats("A1, C3", 20, booked),
                    "Rejected seat 'A1' because it is already booked");

            List<String> valid = seatService.parseAndValidateSeats("C3, C4", 20, booked);
            assertTrue(valid.size() == 2 && valid.contains("C3") && valid.contains("C4"),
                    "Successfully accepted available seats C3 and C4");
        });

        // =====================================================================
        // SECTION 2: BOOKING WORKFLOWS & PRICING TESTS (TESTS 8 - 18)
        // =====================================================================
        System.out.println("\n--- SECTION 2: BOOKING WORKFLOWS & PRICING (TESTS 8 - 18) ---");

        // TEST 8: Create booking with one seat
        runTest("8. Create Booking with Single Seat (BookingService.bookTickets)", () -> {
            List<String> seats = Collections.singletonList("A1");
            Booking b = bookingService.bookTickets(fCustId1, "P5 Customer One", fShowId, seats);
            assertTrue(b != null, "Booking object returned");
            assertTrue(b.getBookingId() != null && b.getBookingId().startsWith("B"), "Booking ID generated");
            assertTrue(b.getTotalAmount() == 250.0, "Total amount is Rs. 250.00 for 1 ticket");
            assertTrue(b.getSeatNumbers().size() == 1, "Booking has 1 reserved seat");
            assertTrue(b.getSeatNumbers().contains("A1"), "Seat is A1");
            createdBookingIds.add(b.getBookingId());

            // Verify in MySQL
            Set<String> reservedInDB = bookingService.getReservedSeats(fShowId);
            assertTrue(reservedInDB.contains("A1"), "MySQL booking_seats table contains seat A1");
        });

        // TEST 9: Create booking with multiple seats
        runTest("9. Create Booking with Multiple Seats (3 seats)", () -> {
            List<String> seats = Arrays.asList("B1", "B2", "B3");
            Booking b = bookingService.bookTickets(fCustId1, "P5 Customer One", fShowId, seats);
            assertTrue(b != null, "Multi-seat booking created");
            assertTrue(b.getSeatNumbers().size() == 3, "Booking has 3 reserved seats");
            assertTrue(b.getTotalAmount() == 750.0, "Total amount is 3 * 250 = Rs. 750.00");
            createdBookingIds.add(b.getBookingId());

            // Verify in MySQL
            Set<String> reservedInDB = bookingService.getReservedSeats(fShowId);
            assertTrue(reservedInDB.contains("B1") && reservedInDB.contains("B2") && reservedInDB.contains("B3"),
                    "MySQL booking_seats table contains all 3 seats");
        });

        // TEST 10: Verify correct total price calculation
        runTest("10. Verify Total Price Calculation (BigDecimal Precision)", () -> {
            double price1 = bookingService.calculateTotalPrice(1, 250.0);
            assertTrue(price1 == 250.0, "1 ticket @ 250 = 250.00");

            double price3 = bookingService.calculateTotalPrice(3, 220.50);
            assertTrue(price3 == 661.50, "3 tickets @ 220.50 = 661.50");

            assertThrows(IllegalArgumentException.class, () ->
                    bookingService.calculateTotalPrice(0, 200.0), "Rejected 0 seats");

            assertThrows(IllegalArgumentException.class, () ->
                    bookingService.calculateTotalPrice(-2, 200.0), "Rejected negative seats");
        });

        // TEST 11: Verify booking ID generation
        runTest("11. Verify Booking ID Generation (Unique & <= 20 chars)", () -> {
            String id1 = BookingService.generateBookingId();
            String id2 = BookingService.generateBookingId();
            assertTrue(id1.startsWith("B"), "Booking ID starts with 'B'");
            assertTrue(id1.length() <= 20, "Booking ID length " + id1.length() + " <= 20");
            assertFalse(id1.equals(id2), "Generated IDs are distinct");
        });

        // TEST 12: Retrieve booking details
        runTest("12. Retrieve Booking Details (BookingService.getBookingById)", () -> {
            String firstBookingId = createdBookingIds.get(0);
            Booking retrieved = bookingService.getBookingById(firstBookingId);
            assertTrue(retrieved != null, "Booking retrieved by ID");
            assertTrue(retrieved.getBookingId().equalsIgnoreCase(firstBookingId), "Booking ID matches");
            assertTrue(retrieved.getMovieTitle() != null && !retrieved.getMovieTitle().isEmpty(),
                    "Movie title populated: " + retrieved.getMovieTitle());
            assertTrue(retrieved.getSeatNumbers().contains("A1"), "Seats populated from booking_seats");
        });

        // TEST 13: Retrieve booking history for correct customer
        runTest("13. Retrieve Booking History for Customer", () -> {
            List<Booking> history = bookingService.getCustomerBookings(fCustId1);
            assertTrue(history != null && history.size() >= 2, "Customer has at least 2 bookings recorded");
            for (Booking b : history) {
                assertTrue(b.getUserId() == fCustId1, "Booking belongs to Customer 1");
            }
        });

        // TEST 14: Reject empty seat selection
        runTest("14. Reject Empty Seat Selection", () -> {
            assertThrows(IllegalArgumentException.class, () ->
                    bookingService.bookTickets(fCustId1, "P5 Customer", fShowId, Collections.emptyList()),
                    "Rejected empty seat list");

            assertThrows(IllegalArgumentException.class, () ->
                    bookingService.bookTickets(fCustId1, "P5 Customer", fShowId, null),
                    "Rejected null seat list");
        });

        // TEST 15: Reject already-booked seat
        runTest("15. Reject Already-Booked Seat (A1 was booked in Test 8)", () -> {
            List<String> seats = Collections.singletonList("A1");
            assertThrows(IllegalArgumentException.class, () ->
                    bookingService.bookTickets(fCustId2, "P5 Customer Two", fShowId, seats),
                    "Rejected attempt to book already-reserved seat A1");
        });

        // TEST 16: Reject duplicate seats in request
        runTest("16. Reject Duplicate Seats in Request", () -> {
            List<String> duplicateSeats = Arrays.asList("C1", "C2", "C1");
            assertThrows(IllegalArgumentException.class, () ->
                    bookingService.bookTickets(fCustId1, "P5 Customer", fShowId, duplicateSeats),
                    "Rejected duplicate seat 'C1' in selection list");
        });

        // TEST 17: Reject invalid show ID
        runTest("17. Reject Invalid Show ID", () -> {
            assertThrows(IllegalArgumentException.class, () ->
                    bookingService.bookTickets(fCustId1, "P5 Customer", 999999, Collections.singletonList("A1")),
                    "Rejected non-existent show ID 999999");
        });

        // TEST 18: Reject invalid customer ID
        runTest("18. Reject Invalid Customer ID", () -> {
            assertThrows(IllegalArgumentException.class, () ->
                    bookingService.bookTickets(-1, "Anonymous", fShowId, Collections.singletonList("C1")),
                    "Rejected negative customer ID");
        });

        // =====================================================================
        // SECTION 3: TRANSACTION & INTEGRITY TESTS (TESTS 19 - 25)
        // =====================================================================
        System.out.println("\n--- SECTION 3: JDBC TRANSACTIONS & INTEGRITY (TESTS 19 - 25) ---");

        // TEST 19: Verify booking header and seat rows committed together
        runTest("19. Atomic Commit: Header and Seat Rows Saved Together", () -> {
            List<String> testSeats = Arrays.asList("C1", "C2");
            Booking b = bookingService.bookTickets(fCustId1, "P5 Customer One", fShowId, testSeats);
            createdBookingIds.add(b.getBookingId());

            try (Connection conn = DBConnection.getConnection()) {
                // Verify header
                try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM bookings WHERE booking_id = ?")) {
                    ps.setString(1, b.getBookingId());
                    try (ResultSet rs = ps.executeQuery()) {
                        assertTrue(rs.next() && rs.getInt(1) == 1, "Booking header exists in MySQL bookings table");
                    }
                }
                // Verify seats
                try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM booking_seats WHERE booking_id = ?")) {
                    ps.setString(1, b.getBookingId());
                    try (ResultSet rs = ps.executeQuery()) {
                        assertTrue(rs.next() && rs.getInt(1) == 2, "Both 2 seat rows exist in MySQL booking_seats table");
                    }
                }
            }
        });

        // TEST 20: Force failure during seat insertion and verify rollback
        final String testRollbackBookingId = "B_ROLLBACK_" + (timestamp % 10000);
        runTest("20. Force Failure During Seat Insertion (Trigger Rollback)", () -> {
            Booking badBooking = new Booking(testRollbackBookingId, fCustId1, fShowId, 500.0, null, "CONFIRMED");
            // Deliberately provide a seat that violates uk_show_seat (A1 is already booked in Test 8)
            List<String> seatsWithCollision = Arrays.asList("D1", "A1");

            try {
                bookingDAO.createBookingTransactional(badBooking, seatsWithCollision);
                throw new AssertionError("Transaction should have failed due to duplicate seat A1");
            } catch (SQLException expected) {
                // Expected failure caught
                assertTrue(expected.getErrorCode() == 1062 || expected.getMessage().contains("already been booked"),
                        "Expected duplicate seat collision caught");
            }
        });

        // TEST 21: Verify no partial booking remains after rollback
        runTest("21. Verify Zero Partial Booking Remains After Rollback", () -> {
            try (Connection conn = DBConnection.getConnection()) {
                // Check header
                try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM bookings WHERE booking_id = ?")) {
                    ps.setString(1, testRollbackBookingId);
                    try (ResultSet rs = ps.executeQuery()) {
                        assertTrue(rs.next() && rs.getInt(1) == 0,
                                "No partial header remains in bookings table (Rolled back successfully!)");
                    }
                }
                // Check seat D1
                try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM booking_seats WHERE booking_id = ?")) {
                    ps.setString(1, testRollbackBookingId);
                    try (ResultSet rs = ps.executeQuery()) {
                        assertTrue(rs.next() && rs.getInt(1) == 0,
                                "No orphaned seat rows exist in booking_seats table (Zero partial records!)");
                    }
                }
            }
        });

        // TEST 22: Attempt duplicate seat booking from second customer
        runTest("22. Concurrent Double-Booking Attempt from Second Customer", () -> {
            // Customer 1 books seat D2
            Booking bCust1 = bookingService.bookTickets(fCustId1, "Customer 1", fShowId, Collections.singletonList("D2"));
            createdBookingIds.add(bCust1.getBookingId());

            // Customer 2 attempts to book D2 simultaneously
            try {
                bookingService.bookTickets(fCustId2, "Customer 2", fShowId, Collections.singletonList("D2"));
                throw new AssertionError("Customer 2 should have been rejected for seat D2");
            } catch (IllegalArgumentException | IllegalStateException expected) {
                assertTrue(expected.getMessage().contains("already booked") ||
                           expected.getMessage().contains("booked by another customer"),
                        "Double-booking attempt properly intercepted");
            }
        });

        // TEST 23: Verify unique constraint uk_show_seat prevents double-booking
        runTest("23. Verify Composite Unique Constraint uk_show_seat Enforcement", () -> {
            // Direct insertion attempt of duplicate seat D2 on fShowId
            String sql = "INSERT INTO booking_seats (booking_id, show_id, seat_number) VALUES ('B_FORCE_DUP', ?, 'D2')";
            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, fShowId);
                ps.executeUpdate();
                throw new AssertionError("Database should have rejected duplicate seat reservation");
            } catch (SQLException expected) {
                assertTrue(expected.getErrorCode() == 1062 || expected.getMessage().toLowerCase().contains("duplicate"),
                        "MySQL error 1062 uk_show_seat constraint enforced");
            }
        });

        // TEST 24: Verify booking history remains consistent
        runTest("24. Verify Booking History Consistency", () -> {
            List<Booking> c1Bookings = bookingService.getCustomerBookings(fCustId1);
            assertTrue(!c1Bookings.isEmpty(), "Customer 1 has bookings recorded");
            for (Booking b : c1Bookings) {
                assertTrue(b.getUserId() == fCustId1, "All bookings belong strictly to Customer 1");
                assertTrue(!b.getSeatNumbers().isEmpty(), "Every booking has its reserved seats mapped");
            }
        });

        // TEST 25: Verify customer privacy isolation (cannot view another customer's bookings)
        runTest("25. Customer Privacy & Data Isolation", () -> {
            List<Booking> c2Bookings = bookingService.getCustomerBookings(fCustId2);
            // Customer 2 has no successful bookings in our test run
            for (Booking b : c2Bookings) {
                assertTrue(b.getUserId() == fCustId2, "Customer 2 cannot see Customer 1's bookings");
            }
            boolean leaked = c2Bookings.stream().anyMatch(b -> b.getUserId() == fCustId1);
            assertFalse(leaked, "Zero data leakage between customer booking histories");
        });

        // =====================================================================
        // SECTION 4: MULTI-PHASE REGRESSIONS (TESTS 26 - 30)
        // =====================================================================
        System.out.println("\n--- SECTION 4: MULTI-PHASE REGRESSIONS (TESTS 26 - 30) ---");

        // TEST 26: Phase 2 ModelTest regression
        runTest("26. Phase 2 Model Validations and OOP Regression", () -> {
            Movie m = new Movie("Reg Movie", "Action", 120, "English", 8.0, 200.0);
            assertTrue(m.getDisplayDetails().contains("Reg Movie"), "Movie display details intact");

            User u = new Customer("Reg User", "reg@cinebook.com", "hash");
            assertTrue(u.getRoleDisplayName().equals("CineBook Customer"), "Runtime polymorphism intact");
        });

        // TEST 27: Phase 3 DatabaseTest regression
        runTest("27. Phase 3 Database Constraints Regression", () -> {
            assertTrue(DBConnection.testConnection(), "Database connection factory healthy");
            Movie fetched = movieService.getMovieById(fMovieId);
            assertTrue(fetched != null && fetched.getMovieId() == fMovieId, "Movie retrieval by ID intact");
        });

        // TEST 28: Phase 4 Movie & Show Workflow regression
        runTest("28. Phase 4 Movie and Show Service Regression", () -> {
            List<Movie> all = movieService.getAllMovies();
            assertTrue(all != null && !all.isEmpty(), "Movie catalog accessible");

            List<Show> shows = showService.getShowsByMovieId(fMovieId);
            assertTrue(shows != null && !shows.isEmpty(), "Shows accessible by movie ID");
        });

        // TEST 29: Authentication and RBAC regression
        runTest("29. Authentication & RBAC Regression", () -> {
            Customer loginCust = customerService.loginCustomer(testCustEmail1, "pass123");
            assertTrue(loginCust != null && loginCust.getUserId() == fCustId1, "Customer login intact");

            Admin admin = customerService.loginAdmin("admin@cinebook.com", "admin123");
            assertTrue(admin != null, "Admin login intact");
        });

        // TEST 30: Clean exit & resource health verification
        runTest("30. System Resource Cleanliness & Graceful Shutdown", () -> {
            try (Connection conn = DBConnection.getConnection()) {
                assertTrue(conn != null && !conn.isClosed(), "Connection pool returns valid connection");
            }
        });

        // =====================================================================
        // CLEANUP TEMPORARY TEST DATA
        // =====================================================================
        System.out.print("\n[CLEANUP] Cleaning temporary test records ... ");
        try (Connection conn = DBConnection.getConnection()) {
            // Delete created bookings and cascaded seats
            for (String bId : createdBookingIds) {
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM bookings WHERE booking_id = ?")) {
                    ps.setString(1, bId);
                    ps.executeUpdate();
                }
            }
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
            // Delete test customers
            if (fCustId1 > 0) {
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM users WHERE user_id = ?")) {
                    ps.setInt(1, fCustId1);
                    ps.executeUpdate();
                }
            }
            if (fCustId2 > 0) {
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM users WHERE user_id = ?")) {
                    ps.setInt(1, fCustId2);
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
        System.out.println("  TOTAL PHASE 5 SCENARIOS TESTED : " + totalTests);
        System.out.println("  SCENARIOS PASSED               : " + passedTests);
        System.out.println("  SCENARIOS FAILED               : " + (totalTests - passedTests));
        if (passedTests == totalTests) {
            System.out.println("  PHASE 5 STATUS                 : ALL 30 TESTS PASSED! [100%]");
        } else {
            System.out.println("  PHASE 5 STATUS                 : SOME TESTS FAILED!");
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
