package test;

import database.*;
import model.*;
import service.BookingService;
import service.CustomerService;
import service.MovieService;
import service.ReportService;
import service.SeatService;
import service.ShowService;
import util.InputValidator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Phase 7 Master Test Suite: Final Integration, Code Audit & Concurrency Verification.
 * 
 * Verifies 35 comprehensive end-to-end integration and negative scenarios:
 * - Part 1 (Tests 1-20): Complete 20-Step End-to-End Application Lifecycle Workflow
 * - Part 2 (Tests 21-30): Exhaustive Negative Scenarios & Defensive Bounds Validation
 * - Part 3 (Tests 31-33): Multi-Threaded Concurrency & Race Condition Verification
 * - Part 4 (Tests 34-35): Relational Safeguards & Historical Data Protection
 */
public class Phase7Test {
    private static int totalTests = 0;
    private static int passedTests = 0;

    public static void main(String[] args) {
        System.out.println("=======================================================================");
        System.out.println("     CINEBOOK - PHASE 7: MASTER INTEGRATION & AUDIT TEST SUITE         ");
        System.out.println("=======================================================================\n");

        // Verify Pre-flight DB Connection
        System.out.print("[PRE-FLIGHT] Checking MySQL Database Connectivity ... ");
        if (!DBConnection.testConnection()) {
            System.out.println("FAILED!");
            System.err.println("[BLOCKER] Cannot connect to cinebook_db on MySQL server.");
            System.exit(1);
        }
        System.out.println("CONNECTED (cinebook_db ready)\n");

        BookingService bookingService = new BookingService();
        MovieService movieService = new MovieService();
        ShowService showService = new ShowService();
        CustomerService customerService = new CustomerService();
        SeatService seatService = new SeatService();
        ReportService reportService = new ReportService();

        BookingDAO bookingDAO = new BookingDAO();
        ReportDAO reportDAO = new ReportDAO();
        ShowDAO showDAO = new ShowDAO();
        MovieDAO movieDAO = new MovieDAO();
        CustomerDAO customerDAO = new CustomerDAO();

        long timestamp = System.currentTimeMillis();
        final int[] testMovieId = new int[1];
        final int[] testShowId = new int[1];
        final int[] testPastShowId = new int[1];
        String testCustEmail = "p7_alice_" + timestamp + "@cinebook.com";
        String testBobEmail = "p7_bob_" + timestamp + "@cinebook.com";
        List<String> createdBookingIds = new ArrayList<>();
        List<Integer> createdUserIds = new ArrayList<>();

        // Test entities storage
        final Customer[] customerAlice = new Customer[1];
        final Customer[] customerBob = new Customer[1];
        final Movie[] testMovie = new Movie[1];
        final Show[] testShow = new Show[1];
        final Booking[] bookingAlice = new Booking[1];
        final Booking[] rebookedBob = new Booking[1];

        // =====================================================================
        // PART 1: COMPLETE 20-STEP END-TO-END LIFECYCLE WORKFLOW (TESTS 1 - 20)
        // =====================================================================
        System.out.println("--- PART 1: COMPLETE 20-STEP END-TO-END LIFECYCLE WORKFLOW (TESTS 1 - 20) ---");

        // STEP 1: Register customer Alice
        runTest("Step 1. Register a New Customer Account (Alice)", () -> {
            customerAlice[0] = customerService.registerCustomer("Alice Wonderland", testCustEmail, "alicePass123", "alicePass123");
            assertNotNull(customerAlice[0], "Customer must be registered");
            assertTrue(customerAlice[0].getUserId() > 0, "Customer must have valid assigned user_id");
            createdUserIds.add(customerAlice[0].getUserId());
        });

        // STEP 2: Log in as Alice
        runTest("Step 2. Authenticate Customer Login with Credentials", () -> {
            Customer loggedIn = customerService.loginCustomer(testCustEmail, "alicePass123");
            assertNotNull(loggedIn, "Customer login must succeed");
            assertEquals(customerAlice[0].getUserId(), loggedIn.getUserId(), "User ID must match");
            assertEquals("CUSTOMER", loggedIn.getRole(), "Role must be CUSTOMER");
        });

        // STEP 3: Setup & View Available Movies
        runTest("Step 3. Browse Movie Catalog (MovieService.getAllMovies)", () -> {
            testMovie[0] = new Movie("P7 Odyssey " + timestamp, "Sci-Fi", 155, "English", 8.8, 260.0);
            movieService.addMovie(testMovie[0]);
            testMovieId[0] = testMovie[0].getMovieId();

            List<Movie> catalog = movieService.getAllMovies();
            assertNotNull(catalog, "Movie catalog must not be null");
            assertTrue(!catalog.isEmpty(), "Movie catalog must contain records");
            assertTrue(catalog.stream().anyMatch(m -> m.getMovieId() == testMovie[0].getMovieId()), "Added movie must be present");
        });

        // STEP 4: Search & Filter Movies
        runTest("Step 4. Search and Filter Movies by Title & Genre", () -> {
            List<Movie> searchRes = movieService.searchMoviesByTitle("Odyssey");
            assertTrue(searchRes.stream().anyMatch(m -> m.getMovieId() == testMovie[0].getMovieId()), "Search by title must find movie");

            List<Movie> genreRes = movieService.getMoviesByGenre("Sci-Fi");
            assertTrue(genreRes.stream().anyMatch(m -> m.getMovieId() == testMovie[0].getMovieId()), "Filter by genre must find movie");
        });

        // STEP 5: View Available Shows
        runTest("Step 5. Schedule & View Upcoming Screenings for Movie", () -> {
            LocalDate futureDate = LocalDate.now().plusDays(7);
            testShow[0] = new Show(0, testMovieId[0], testMovie[0].getTitle(), futureDate, LocalTime.of(18, 0), 1, 25, 260.0);
            showService.addShow(testShow[0]);
            testShowId[0] = testShow[0].getShowId();

            List<Show> movieShows = showService.getShowsByMovieId(testMovieId[0]);
            assertTrue(!movieShows.isEmpty(), "Shows list must not be empty");
            assertTrue(movieShows.stream().anyMatch(s -> s.getShowId() == testShowId[0]), "Created show must be in list");
        });

        // STEP 6: Select Show & Inspect Details
        runTest("Step 6. Select Show and Verify Attributes", () -> {
            Show selected = showService.getShowById(testShowId[0]);
            assertNotNull(selected, "Show must be found");
            assertEquals(1, selected.getScreenNumber(), "Screen number must be 1");
            assertEquals(25, selected.getTotalSeats(), "Total capacity must be 25");
            assertEquals(260.0, selected.getTicketPrice(), 0.001, "Price must be Rs. 260.00");
        });

        // STEP 7: Display Seat Layout & Real-time Availability
        runTest("Step 7. Render 2D Seat Matrix (Screen 1, 25 seats = rows A-E)", () -> {
            Set<String> booked = bookingService.getReservedSeats(testShowId[0]);
            String[][] matrix = seatService.buildSeatMatrix(testShow[0].getTotalSeats());
            assertEquals(5, matrix.length, "25 seats should create 5 rows (A through E)");
            assertEquals(5, matrix[0].length, "Columns per row should be 5");
            assertTrue(booked.isEmpty(), "Initially no seats should be booked");
        });

        // STEP 8: Select Multiple Available Seats
        runTest("Step 8. Select and Validate Seats (A1, A2)", () -> {
            Set<String> booked = bookingService.getReservedSeats(testShowId[0]);
            List<String> validated = seatService.parseAndValidateSeats("A1, A2", testShow[0].getTotalSeats(), booked);
            assertEquals(List.of("A1", "A2"), validated, "Seats A1 and A2 must be validated");
        });

        // STEP 9: Price Calculation & Simulated Payment
        runTest("Step 9. Calculate Financial Total with 2-Decimal Precision", () -> {
            double total = bookingService.calculateTotalPrice(2, testShow[0].getTicketPrice());
            assertEquals(520.00, total, 0.001, "2 tickets @ Rs. 260.00 must equal Rs. 520.00");
        });

        // STEP 10: Confirm Booking & Atomic Persistence
        runTest("Step 10. Confirm Booking & Atomic JDBC Persistence", () -> {
            bookingAlice[0] = bookingService.bookTickets(customerAlice[0].getUserId(), customerAlice[0].getName(), testShowId[0], List.of("A1", "A2"));
            assertNotNull(bookingAlice[0], "Booking object must be returned");
            assertEquals("CONFIRMED", bookingAlice[0].getStatus(), "Status must be CONFIRMED");
            assertEquals(520.00, bookingAlice[0].getTotalAmount(), 0.01, "Total must be 520.00");
            createdBookingIds.add(bookingAlice[0].getBookingId());

            // Verify seats in database
            Set<String> reservedNow = bookingService.getReservedSeats(testShowId[0]);
            assertTrue(reservedNow.contains("A1") && reservedNow.contains("A2"), "Seats A1 and A2 must now be reserved");
        });

        // STEP 11: Customer Booking History Verification
        runTest("Step 11. Customer Booking History Reflects Confirmed Reservation", () -> {
            List<Booking> aliceHistory = bookingService.getCustomerBookings(customerAlice[0].getUserId());
            assertTrue(aliceHistory.stream().anyMatch(b -> b.getBookingId().equalsIgnoreCase(bookingAlice[0].getBookingId())),
                    "Alice history must contain booking");
        });

        // STEP 12: Admin Login
        runTest("Step 12. Authenticate Admin Login", () -> {
            Admin admin = customerService.loginAdmin("admin@cinebook.com", "admin123");
            assertNotNull(admin, "Admin login must succeed");
            assertEquals("ADMIN", admin.getRole(), "Role must be ADMIN");
        });

        // STEP 13: Admin View All Bookings
        runTest("Step 13. Admin Reviews Global Bookings List", () -> {
            List<Booking> allBookings = bookingService.getAllBookings();
            assertTrue(allBookings.stream().anyMatch(b -> b.getBookingId().equalsIgnoreCase(bookingAlice[0].getBookingId())),
                    "Admin global list must contain Alice's booking");
        });

        // STEP 14: Admin Sales & Occupancy Reports
        runTest("Step 14. Admin Accesses Executive Analytics & Occupancy Reports", () -> {
            SalesReportKPI kpi = reportService.getKPIs();
            assertNotNull(kpi, "KPIs must be available");
            assertTrue(kpi.getTotalConfirmedBookings() >= 1, "Confirmed count must be at least 1");
            assertTrue(kpi.getGrossRevenue() >= 520.00, "Gross revenue must include 520.00");

            List<ShowOccupancyReport> occ = reportService.getShowWiseOccupancyReport();
            Optional<ShowOccupancyReport> optShow = occ.stream().filter(s -> s.getShowId() == testShowId[0]).findFirst();
            assertTrue(optShow.isPresent(), "Occupancy report must contain show");
            assertEquals(2, optShow.get().getReservedSeats(), "Reserved seats must be 2");
            assertEquals(23, optShow.get().getAvailableSeats(), "Available seats must be 23");
            assertEquals(8.00, optShow.get().getOccupancyPercentage(), 0.01, "Occupancy must be (2/25)*100 = 8.00%");
        });

        // STEP 15: Return to Customer Session
        runTest("Step 15. Customer Resumes Session & Verifies Active Reservation", () -> {
            Booking fetched = bookingService.getBookingById(bookingAlice[0].getBookingId());
            assertEquals("CONFIRMED", fetched.getStatus(), "Booking must still be CONFIRMED");
            assertTrue(bookingService.isCancellationAllowed(fetched), "Cancellation must be allowed prior to showtime");
        });

        // STEP 16: Customer Cancels Booking Before Showtime
        runTest("Step 16. Customer Cancels Ticket Reservation", () -> {
            Booking cancelled = bookingService.cancelBooking(bookingAlice[0].getBookingId(), customerAlice[0].getUserId());
            assertEquals("CANCELLED", cancelled.getStatus(), "Status must transition to CANCELLED");
            assertNotNull(cancelled.getCancellationDate(), "Cancellation timestamp must be recorded");
        });

        // STEP 17: Verify 100% Refund Details
        runTest("Step 17. Verify 100% Refund Issued (Rs. 520.00)", () -> {
            Booking cancelled = bookingDAO.getBookingById(bookingAlice[0].getBookingId());
            assertEquals(520.00, cancelled.getRefundAmount(), 0.001, "Refund amount must equal original amount Rs. 520.00");
        });

        // STEP 18: Verify Seats Released & Archived
        runTest("Step 18. Verify Seats Released from booking_seats & Moved to cancelled_booking_seats", () -> {
            Set<String> activeSeats = bookingService.getReservedSeats(testShowId[0]);
            assertFalse(activeSeats.contains("A1"), "Seat A1 must be released from active holds");
            assertFalse(activeSeats.contains("A2"), "Seat A2 must be released from active holds");

            List<String> historicalSeats = bookingDAO.getBookingSeatsByBookingId(bookingAlice[0].getBookingId());
            assertEquals(List.of("A1", "A2"), historicalSeats, "UNION ALL must retrieve archived historical seats");
        });

        // STEP 19: Second Customer Re-Books the Released Seats
        runTest("Step 19. Customer Bob Successfully Re-Books Previously Cancelled Seats (A1, A2)", () -> {
            customerBob[0] = customerService.registerCustomer("Bob Builder", testBobEmail, "bobPass123", "bobPass123");
            createdUserIds.add(customerBob[0].getUserId());

            // Bob books the exact same seats A1, A2 that Alice cancelled
            rebookedBob[0] = bookingService.bookTickets(customerBob[0].getUserId(), customerBob[0].getName(), testShowId[0], List.of("A1", "A2"));
            assertNotNull(rebookedBob[0], "Bob's booking must succeed");
            assertEquals("CONFIRMED", rebookedBob[0].getStatus(), "Bob's booking must be CONFIRMED");
            assertEquals(List.of("A1", "A2"), rebookedBob[0].getSeatNumbers(), "Bob must receive seats A1 and A2");
            createdBookingIds.add(rebookedBob[0].getBookingId());
        });

        // STEP 20: Verify Both Booking Histories are Consistent
        runTest("Step 20. Verify Both Customer Histories (Alice Cancelled vs Bob Confirmed)", () -> {
            List<Booking> aliceHistory = bookingService.getCustomerBookings(customerAlice[0].getUserId());
            Booking aliceB = aliceHistory.stream().filter(b -> b.getBookingId().equalsIgnoreCase(bookingAlice[0].getBookingId())).findFirst().orElse(null);
            assertNotNull(aliceB, "Alice must see her booking");
            assertEquals("CANCELLED", aliceB.getStatus(), "Alice booking must be CANCELLED");
            assertEquals(List.of("A1", "A2"), aliceB.getSeatNumbers(), "Alice must see historical seats A1, A2");

            List<Booking> bobHistory = bookingService.getCustomerBookings(customerBob[0].getUserId());
            Booking bobB = bobHistory.stream().filter(b -> b.getBookingId().equalsIgnoreCase(rebookedBob[0].getBookingId())).findFirst().orElse(null);
            assertNotNull(bobB, "Bob must see his booking");
            assertEquals("CONFIRMED", bobB.getStatus(), "Bob booking must be CONFIRMED");
            assertEquals(List.of("A1", "A2"), bobB.getSeatNumbers(), "Bob must see active seats A1, A2");
        });

        // =====================================================================
        // PART 2: NEGATIVE SCENARIOS & DEFENSIVE BOUNDS (TESTS 21 - 30)
        // =====================================================================
        System.out.println("\n--- PART 2: NEGATIVE SCENARIOS & DEFENSIVE BOUNDS (TESTS 21 - 30) ---");

        // TEST 21: Invalid Credentials
        runTest("21. Reject Login with Bad Credentials", () -> {
            Customer bad = customerService.loginCustomer(testCustEmail, "wrongPass!");
            assertTrue(bad == null, "Login must fail with incorrect password");
        });

        // TEST 22: Duplicate Registration Email
        runTest("22. Reject Duplicate Registration Email", () -> {
            assertThrows(IllegalArgumentException.class, () -> {
                customerService.registerCustomer("Clone Alice", testCustEmail, "pass123", "pass123");
            });
        });

        // TEST 23: Booking an Already-Booked Seat
        runTest("23. Reject Booking an Already-Booked Seat (A1 is held by Bob)", () -> {
            assertThrows(IllegalArgumentException.class, () -> {
                bookingService.bookTickets(customerAlice[0].getUserId(), "Alice", testShowId[0], List.of("A1"));
            });
        });

        // TEST 24: Selecting Out-of-Range Seat
        runTest("24. Reject Out-of-Range Seat Selection (F1 in a 25-seat show)", () -> {
            assertThrows(IllegalArgumentException.class, () -> {
                bookingService.bookTickets(customerAlice[0].getUserId(), "Alice", testShowId[0], List.of("F1"));
            });
        });

        // TEST 25: Unauthorized Customer Cancellation
        runTest("25. Reject Cancellation Attempted by Unauthorized Customer", () -> {
            assertThrows(IllegalArgumentException.class, () -> {
                // Alice attempts to cancel Bob's active booking
                bookingService.cancelBooking(rebookedBob[0].getBookingId(), customerAlice[0].getUserId());
            });
        });

        // TEST 26: Cancellation of Past Show
        runTest("26. Reject Cancellation for a Screening that Has Already Started", () -> {
            LocalDate pastDate = LocalDate.now().minusDays(1);
            Show pastShow = new Show(0, testMovieId[0], testMovie[0].getTitle(), pastDate, LocalTime.of(10, 0), 2, 20, 200.0);
            showDAO.addShow(pastShow);
            testPastShowId[0] = pastShow.getShowId();

            String pastBId = BookingService.generateBookingId();
            createdBookingIds.add(pastBId);
            Booking pastB = new Booking(pastBId, customerAlice[0].getUserId(), testPastShowId[0], 200.0,
                    new java.sql.Timestamp(System.currentTimeMillis() - 86400000L), "CONFIRMED");
            bookingDAO.createBookingTransactional(pastB, List.of("B1"));

            Booking fetchedPast = bookingDAO.getBookingById(pastBId);
            assertFalse(bookingService.isCancellationAllowed(fetchedPast), "Past show cannot be cancelled");
            assertThrows(IllegalStateException.class, () -> {
                bookingService.cancelBooking(pastBId, customerAlice[0].getUserId());
            });
        });

        // TEST 27: Cancelling an Already-Cancelled Booking
        runTest("27. Reject Re-cancelling an Already-Cancelled Booking (Idempotency)", () -> {
            assertThrows(IllegalStateException.class, () -> {
                bookingService.cancelBooking(bookingAlice[0].getBookingId(), customerAlice[0].getUserId());
            });
        });

        // TEST 28: Overlapping Show Schedule Detection
        runTest("28. Prevent Overlapping Shows on the Same Screen & Date", () -> {
            // Show runs on screen 1 from 18:00 + 155 min = 20:35
            // Attempt to schedule conflicting show at 19:00 on same screen
            Show conflictShow = new Show(0, testMovieId[0], testMovie[0].getTitle(),
                    testShow[0].getShowDate(), LocalTime.of(19, 0), 1, 20, 260.0);
            assertThrows(IllegalArgumentException.class, () -> {
                showService.addShow(conflictShow);
            });
        });

        // TEST 29: Unauthorized Admin Portal Access
        runTest("29. RBAC: Prevent Customer Account from Logging into Admin Portal", () -> {
            assertThrows(SecurityException.class, () -> {
                customerService.loginAdmin(testCustEmail, "alicePass123");
            });
        });

        // TEST 30: Input Validator Consistency (Extended Regex)
        runTest("30. InputValidator Extended Regex Supports High-Capacity Theatres", () -> {
            assertTrue(InputValidator.isValidSeatFormat("A1"), "A1 must be valid");
            assertTrue(InputValidator.isValidSeatFormat("J10"), "J10 must be valid");
            assertFalse(InputValidator.isValidSeatFormat("1A"), "1A must be invalid");
            assertFalse(InputValidator.isValidSeatFormat(""), "Empty must be invalid");
        });

        // =====================================================================
        // PART 3: MULTI-THREADED CONCURRENCY & RACE CONDITIONS (TESTS 31 - 33)
        // =====================================================================
        System.out.println("\n--- PART 3: MULTI-THREADED CONCURRENCY & RACE CONDITIONS (TESTS 31 - 33) ---");

        // TEST 31: Concurrent Booking Race Condition (Exact Same Seat "C1")
        runTest("31. Concurrent Multi-Threaded Booking Race Condition (Exact Same Seat C1)", () -> {
            CountDownLatch latch = new CountDownLatch(1);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger failureCount = new AtomicInteger(0);
            List<String> concurrentBookingIds = Collections.synchronizedList(new ArrayList<>());

            Thread t1 = new Thread(() -> {
                try {
                    latch.await();
                    Booking b = bookingService.bookTickets(customerAlice[0].getUserId(), "Alice", testShowId[0], List.of("C1"));
                    successCount.incrementAndGet();
                    concurrentBookingIds.add(b.getBookingId());
                } catch (Exception e) {
                    failureCount.incrementAndGet();
                }
            });

            Thread t2 = new Thread(() -> {
                try {
                    latch.await();
                    Booking b = bookingService.bookTickets(customerBob[0].getUserId(), "Bob", testShowId[0], List.of("C1"));
                    successCount.incrementAndGet();
                    concurrentBookingIds.add(b.getBookingId());
                } catch (Exception e) {
                    failureCount.incrementAndGet();
                }
            });

            t1.start();
            t2.start();
            latch.countDown(); // Fire both threads at the exact same millisecond
            t1.join();
            t2.join();

            createdBookingIds.addAll(concurrentBookingIds);
            assertEquals(1, successCount.get(), "Exactly one concurrent thread must succeed");
            assertEquals(1, failureCount.get(), "Exactly one concurrent thread must be rejected");
        });

        // TEST 32: Database Unique Key uk_show_seat Invariant Under Concurrency
        runTest("32. Database Invariant: Exactly One Active Reservation for Seat C1 in MySQL", () -> {
            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM booking_seats WHERE show_id = ? AND seat_number = 'C1'")) {
                ps.setInt(1, testShowId[0]);
                try (ResultSet rs = ps.executeQuery()) {
                    assertTrue(rs.next(), "Result set must be valid");
                    assertEquals(1, rs.getInt(1), "Exactly one active row must exist for C1");
                }
            }
        });

        // TEST 33: Concurrent Cancellation Race Condition
        runTest("33. Concurrent Multi-Threaded Cancellation Race Condition", () -> {
            Booking bRace = bookingService.bookTickets(customerAlice[0].getUserId(), "Alice", testShowId[0], List.of("D1"));
            createdBookingIds.add(bRace.getBookingId());

            CountDownLatch latch = new CountDownLatch(1);
            AtomicInteger cancelSuccess = new AtomicInteger(0);
            AtomicInteger cancelFail = new AtomicInteger(0);

            Thread t1 = new Thread(() -> {
                try {
                    latch.await();
                    bookingService.cancelBooking(bRace.getBookingId(), customerAlice[0].getUserId());
                    cancelSuccess.incrementAndGet();
                } catch (Exception e) {
                    cancelFail.incrementAndGet();
                }
            });

            Thread t2 = new Thread(() -> {
                try {
                    latch.await();
                    bookingService.cancelBooking(bRace.getBookingId(), customerAlice[0].getUserId());
                    cancelSuccess.incrementAndGet();
                } catch (Exception e) {
                    cancelFail.incrementAndGet();
                }
            });

            t1.start();
            t2.start();
            latch.countDown();
            t1.join();
            t2.join();

            assertEquals(1, cancelSuccess.get(), "Exactly one cancellation transaction must succeed");
            assertEquals(1, cancelFail.get(), "Concurrent cancellation attempt must fail safely");
        });

        // =====================================================================
        // PART 4: RELATIONAL SAFEGUARDS & HISTORICAL PROTECTION (TESTS 34 - 35)
        // =====================================================================
        System.out.println("\n--- PART 4: RELATIONAL SAFEGUARDS & HISTORICAL PROTECTION (TESTS 34 - 35) ---");

        // TEST 34: Movie Deletion Safeguard
        runTest("34. MovieService Blocks Deletion of Movie When Active Bookings Exist", () -> {
            boolean deleted = movieService.deleteMovie(testMovieId[0]);
            assertFalse(deleted, "MovieService must reject deletion when bookings exist");
            assertNotNull(movieService.getMovieById(testMovieId[0]), "Movie must remain in database");
        });

        // TEST 35: Show Deletion Safeguard
        runTest("35. ShowService Blocks Deletion of Show When Active Bookings Exist", () -> {
            boolean deleted = showService.deleteShow(testShowId[0]);
            assertFalse(deleted, "ShowService must reject deletion when bookings exist");
            assertNotNull(showService.getShowById(testShowId[0]), "Show must remain in database");
        });

        // =====================================================================
        // CLEANUP
        // =====================================================================
        System.out.println("\n[CLEANUP] Cleaning temporary test records ... ");
        try (Connection conn = DBConnection.getConnection()) {
            for (String bId : createdBookingIds) {
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM cancelled_booking_seats WHERE booking_id = ?")) {
                    ps.setString(1, bId);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM booking_seats WHERE booking_id = ?")) {
                    ps.setString(1, bId);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM bookings WHERE booking_id = ?")) {
                    ps.setString(1, bId);
                    ps.executeUpdate();
                }
            }

            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM shows WHERE show_id IN (?, ?)")) {
                ps.setInt(1, testShowId[0]);
                ps.setInt(2, testPastShowId[0]);
                ps.executeUpdate();
            }

            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM movies WHERE movie_id = ?")) {
                ps.setInt(1, testMovieId[0]);
                ps.executeUpdate();
            }

            for (Integer uId : createdUserIds) {
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM users WHERE user_id = ?")) {
                    ps.setInt(1, uId);
                    ps.executeUpdate();
                }
            }
            System.out.println("DONE.");
        } catch (SQLException e) {
            System.err.println("[CLEANUP WARNING] Failed to clean test records: " + e.getMessage());
        }

        // =====================================================================
        // SUMMARY
        // =====================================================================
        System.out.println("\n=======================================================================");
        System.out.printf("  TOTAL PHASE 7 SCENARIOS TESTED : %d%n", totalTests);
        System.out.printf("  SCENARIOS PASSED               : %d%n", passedTests);
        System.out.printf("  SCENARIOS FAILED               : %d%n", (totalTests - passedTests));
        if (passedTests == totalTests) {
            System.out.println("  PHASE 7 STATUS                 : ALL 35 TESTS PASSED! [100%]");
        } else {
            System.out.println("  PHASE 7 STATUS                 : SOME TESTS FAILED!");
        }
        System.out.println("=======================================================================");

        if (passedTests != totalTests) {
            System.exit(1);
        }
    }

    private static void runTest(String testName, TestRunnable runnable) {
        totalTests++;
        System.out.printf("[TEST %s] ... ", testName);
        try {
            runnable.run();
            passedTests++;
            System.out.println("PASSED");
        } catch (Throwable t) {
            System.out.println("FAILED!");
            System.err.printf("  -> Error: %s%n", t.getMessage());
            t.printStackTrace();
        }
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) throw new AssertionError("Assertion Failed: " + message);
    }

    private static void assertFalse(boolean condition, String message) {
        if (condition) throw new AssertionError("Assertion Failed: " + message);
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(String.format("%s (Expected: '%s', Actual: '%s')", message, expected, actual));
        }
    }

    private static void assertEquals(double expected, double actual, double delta, String message) {
        if (Math.abs(expected - actual) > delta) {
            throw new AssertionError(String.format("%s (Expected: %.4f, Actual: %.4f)", message, expected, actual));
        }
    }

    private static void assertNotNull(Object obj, String message) {
        if (obj == null) throw new AssertionError("Assertion Failed: " + message);
    }

    private static void assertThrows(Class<? extends Throwable> expectedType, ThrowingRunnable runnable) {
        try {
            runnable.run();
            throw new AssertionError("Expected " + expectedType.getSimpleName() + " was not thrown.");
        } catch (Throwable t) {
            if (!expectedType.isInstance(t)) {
                throw new AssertionError("Wrong exception type thrown: Expected " + expectedType.getSimpleName() +
                        ", got " + t.getClass().getSimpleName() + " (" + t.getMessage() + ")");
            }
        }
    }

    @FunctionalInterface
    interface TestRunnable {
        void run() throws Throwable;
    }

    @FunctionalInterface
    interface ThrowingRunnable {
        void run() throws Throwable;
    }
}
