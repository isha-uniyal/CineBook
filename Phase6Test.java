package test;

import database.*;
import model.*;
import service.BookingService;
import service.CustomerService;
import service.MovieService;
import service.ReportService;
import service.SeatService;
import service.ShowService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

/**
 * Comprehensive integration test suite for CineBook Phase 6:
 * Ticket Cancellation, Refund Management & Administrative Sales Reports.
 * 
 * Verifies 33 distinct test scenarios covering:
 * - Section A (Tests 1 - 8): Cancellation Validations & Eligibility Rules
 * - Section B (Tests 9 - 14): Refund Calculations & Financial Precision
 * - Section C (Tests 15 - 22): Database Consistency, Seat Release & Relational Integrity
 * - Section D (Tests 23 - 27): ACID Transaction Safety & Rollback Testing
 * - Section E (Tests 28 - 33): Administrative Reports & Analytics
 */
public class Phase6Test {
    private static int totalTests = 0;
    private static int passedTests = 0;

    public static void main(String[] args) {
        System.out.println("=======================================================================");
        System.out.println("       CINEBOOK - PHASE 6: CANCELLATIONS, REFUNDS & REPORTS TESTS      ");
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
        ReportService reportService = new ReportService();

        BookingDAO bookingDAO = new BookingDAO();
        ReportDAO reportDAO = new ReportDAO();
        ShowDAO showDAO = new ShowDAO();
        MovieDAO movieDAO = new MovieDAO();
        CustomerDAO customerDAO = new CustomerDAO();

        long timestamp = System.currentTimeMillis();
        int testMovieId = 0;
        int testFutureShowId = 0;
        int testPastShowId = 0;
        int testCustomerId1 = 0;
        int testCustomerId2 = 0;
        String testCustEmail1 = "p6_user1_" + timestamp + "@cinebook.com";
        String testCustEmail2 = "p6_user2_" + timestamp + "@cinebook.com";
        List<String> createdBookingIds = new ArrayList<>();

        // Create prerequisites: Movie, Future Show, Past Show, and Two Customers
        try {
            Movie movie = new Movie("P6 Test Interstellar " + timestamp, "Sci-Fi", 169, "English", 8.9, 250.0);
            movieService.addMovie(movie);
            testMovieId = movie.getMovieId();

            // Future Show (eligible for cancellation, 50 seats = rows A-J)
            LocalDate futureDate = LocalDate.now().plusDays(5);
            Show futureShow = new Show(0, testMovieId, movie.getTitle(), futureDate, LocalTime.of(19, 0), 1, 50, 250.0);
            showService.addShow(futureShow);
            testFutureShowId = futureShow.getShowId();

            // Past Show (for ineligible cancellation testing)
            LocalDate pastDate = LocalDate.now().minusDays(2);
            Show pastShow = new Show(0, testMovieId, movie.getTitle(), pastDate, LocalTime.of(14, 0), 2, 20, 200.0);
            // Insert directly via DAO to bypass future-date validation in ShowService
            showDAO.addShow(pastShow);
            testPastShowId = pastShow.getShowId();

            Customer c1 = customerService.registerCustomer("P6 Customer Alice", testCustEmail1, "pass123", "pass123");
            testCustomerId1 = c1.getUserId();

            Customer c2 = customerService.registerCustomer("P6 Customer Bob", testCustEmail2, "pass456", "pass456");
            testCustomerId2 = c2.getUserId();

        } catch (Exception e) {
            System.err.println("[BLOCKER] Failed to create test prerequisites: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }

        final int fMovieId = testMovieId;
        final int fFutureShowId = testFutureShowId;
        final int fPastShowId = testPastShowId;
        final int fCustId1 = testCustomerId1;
        final int fCustId2 = testCustomerId2;

        // Shared test booking holder
        final String[] sharedBooking1 = new String[1];
        final String[] sharedBooking2 = new String[1];

        // =====================================================================
        // SECTION A: CANCELLATION VALIDATIONS & ELIGIBILITY RULES (TESTS 1 - 8)
        // =====================================================================
        System.out.println("--- SECTION A: CANCELLATION VALIDATIONS & ELIGIBILITY RULES (TESTS 1 - 8) ---");

        // TEST 1: Valid cancellation before show start time
        runTest("1. Valid Booking Cancellation Before Show Start Time", () -> {
            Booking b = bookingService.bookTickets(fCustId1, "P6 Alice", fFutureShowId, List.of("A1", "A2"));
            createdBookingIds.add(b.getBookingId());
            sharedBooking1[0] = b.getBookingId();

            assertTrue(bookingService.isCancellationAllowed(b), "Cancellation should be allowed for future show");
            Booking cancelled = bookingService.cancelBooking(b.getBookingId(), fCustId1);

            assertEquals("CANCELLED", cancelled.getStatus(), "Status should be CANCELLED");
            assertEquals(500.0, cancelled.getRefundAmount(), 0.01, "Refund amount should be Rs. 500.00");
            assertNotNull(cancelled.getCancellationDate(), "Cancellation date must be recorded");
        });

        // TEST 2: Reject cancellation of non-existent booking ID
        runTest("2. Reject Cancellation of Non-Existent Booking ID", () -> {
            assertThrows(IllegalArgumentException.class, () -> {
                bookingService.cancelBooking("NON_EXISTENT_ID_999", fCustId1);
            });
        });

        // TEST 3: Reject cancellation of already-cancelled booking (idempotency)
        runTest("3. Reject Cancellation of Already-Cancelled Booking", () -> {
            assertThrows(IllegalStateException.class, () -> {
                bookingService.cancelBooking(sharedBooking1[0], fCustId1);
            });
        });

        // TEST 4: Reject cancellation attempted by unauthorized customer (ownership validation)
        runTest("4. Reject Cancellation Attempted by Unauthorized Customer", () -> {
            Booking b2 = bookingService.bookTickets(fCustId1, "P6 Alice", fFutureShowId, List.of("B1", "B2"));
            createdBookingIds.add(b2.getBookingId());
            sharedBooking2[0] = b2.getBookingId();

            // Customer 2 attempts to cancel Customer 1's booking
            assertThrows(IllegalArgumentException.class, () -> {
                bookingService.cancelBooking(b2.getBookingId(), fCustId2);
            });
        });

        // TEST 5: Reject cancellation for past / already-started show
        runTest("5. Reject Cancellation for Past / Already-Started Show", () -> {
            String pastBookingId = BookingService.generateBookingId();
            createdBookingIds.add(pastBookingId);

            // Directly insert past booking into database
            Booking pastBooking = new Booking(pastBookingId, fCustId1, fPastShowId, 400.0,
                    new java.sql.Timestamp(System.currentTimeMillis() - 86400000L), "CONFIRMED");
            bookingDAO.createBookingTransactional(pastBooking, List.of("A1", "A2"));

            Booking fetchedPastBooking = bookingDAO.getBookingById(pastBookingId);
            assertFalse(bookingService.isCancellationAllowed(fetchedPastBooking), "Past show booking cannot be eligible for cancellation");

            assertThrows(IllegalStateException.class, () -> {
                bookingService.cancelBooking(pastBookingId, fCustId1);
            });
        });

        // TEST 6: Reject cancellation with null or empty booking ID
        runTest("6. Reject Cancellation with Null or Empty Booking ID", () -> {
            assertThrows(IllegalArgumentException.class, () -> {
                bookingService.cancelBooking(null, fCustId1);
            });
            assertThrows(IllegalArgumentException.class, () -> {
                bookingService.cancelBooking("   ", fCustId1);
            });
        });

        // TEST 7: Administrative cancellation override (userId <= 0)
        runTest("7. Administrative Cancellation Override (userId = 0)", () -> {
            Booking bAdminTest = bookingService.bookTickets(fCustId1, "P6 Alice", fFutureShowId, List.of("C1", "C2"));
            createdBookingIds.add(bAdminTest.getBookingId());

            // Admin cancels on behalf of customer by passing userId = 0
            Booking cancelledByAdmin = bookingService.cancelBooking(bAdminTest.getBookingId(), 0);
            assertEquals("CANCELLED", cancelledByAdmin.getStatus(), "Admin cancellation must succeed");
            assertEquals(500.0, cancelledByAdmin.getRefundAmount(), 0.01, "Admin cancellation should calculate full refund");
        });

        // TEST 8: Booking remains CONFIRMED when cancellation is aborted
        runTest("8. Booking Remains CONFIRMED When Cancellation Is Aborted", () -> {
            Booking checkB2 = bookingDAO.getBookingById(sharedBooking2[0]);
            assertEquals("CONFIRMED", checkB2.getStatus(), "Uncancelled booking must remain CONFIRMED");
            assertEquals(0.0, checkB2.getRefundAmount(), 0.01, "Active booking must have 0.0 refund amount");
        });

        // =====================================================================
        // SECTION B: REFUND CALCULATIONS & FINANCIAL PRECISION (TESTS 9 - 14)
        // =====================================================================
        System.out.println("\n--- SECTION B: REFUND CALCULATIONS & FINANCIAL PRECISION (TESTS 9 - 14) ---");

        // TEST 9: 100% refund calculation for single-seat booking
        runTest("9. 100% Refund Calculation for Single-Seat Booking", () -> {
            Booking bSingle = bookingService.bookTickets(fCustId1, "P6 Alice", fFutureShowId, List.of("D1"));
            createdBookingIds.add(bSingle.getBookingId());

            BigDecimal refund = bookingService.calculateRefund(bSingle);
            assertEquals(250.00, refund.doubleValue(), 0.001, "Single seat refund should be exactly Rs. 250.00");
            assertEquals(2, refund.scale(), "Refund scale should be 2 decimal places");
        });

        // TEST 10: 100% refund calculation for multi-seat booking
        runTest("10. 100% Refund Calculation for Multi-Seat Booking (3 seats)", () -> {
            Booking bMulti = bookingService.bookTickets(fCustId1, "P6 Alice", fFutureShowId, List.of("D2", "D3", "D4"));
            createdBookingIds.add(bMulti.getBookingId());

            BigDecimal refund = bookingService.calculateRefund(bMulti);
            assertEquals(750.00, refund.doubleValue(), 0.001, "Three seats refund should be Rs. 750.00");
        });

        // TEST 11: Financial precision with BigDecimal (odd decimals)
        runTest("11. Financial Precision with BigDecimal (Odd Decimal Values)", () -> {
            int seatCount = 3;
            double oddPrice = 249.99;
            double total = bookingService.calculateTotalPrice(seatCount, oddPrice);
            assertEquals(749.97, total, 0.001, "Total calculation with odd decimal must equal 749.97");
        });

        // TEST 12: Zero refund for already-cancelled booking
        runTest("12. Zero Refund for Already-Cancelled Booking", () -> {
            Booking cancelled = bookingDAO.getBookingById(sharedBooking1[0]);
            BigDecimal refund = bookingService.calculateRefund(cancelled);
            assertEquals(0.00, refund.doubleValue(), 0.001, "Cancelled booking must have 0.00 refund");
        });

        // TEST 13: Zero refund for past show booking
        runTest("13. Zero Refund for Past Show Booking", () -> {
            Show pastShow = showDAO.getShowById(fPastShowId);
            Booking pastB = new Booking("B_PAST_CALC", fCustId1, fPastShowId, 200.0,
                    new java.sql.Timestamp(System.currentTimeMillis() - 86400000L), "CONFIRMED");
            pastB.setShowDate(pastShow.getShowDate());
            pastB.setShowTime(pastShow.getShowTime());

            BigDecimal refund = bookingService.calculateRefund(pastB);
            assertEquals(0.00, refund.doubleValue(), 0.001, "Past show booking must receive 0.00 refund");
        });

        // TEST 14: Model validation: negative refund amount rejection
        runTest("14. Model Validation: Negative Refund Amount Rejection", () -> {
            Booking b = new Booking();
            assertThrows(IllegalArgumentException.class, () -> {
                b.setRefundAmount(-100.0);
            });
        });

        // =====================================================================
        // SECTION C: DATABASE CONSISTENCY & SEAT RELEASE (TESTS 15 - 22)
        // =====================================================================
        System.out.println("\n--- SECTION C: DATABASE CONSISTENCY & SEAT RELEASE (TESTS 15 - 22) ---");

        final String[] seatReleaseBookingId = new String[1];
        final List<String> targetSeats = List.of("E1", "E2");

        // TEST 15: Booking header updated: status becomes 'CANCELLED'
        runTest("15. Booking Header Updated: Status Becomes CANCELLED", () -> {
            Booking b = bookingService.bookTickets(fCustId1, "P6 Alice", fFutureShowId, targetSeats);
            createdBookingIds.add(b.getBookingId());
            seatReleaseBookingId[0] = b.getBookingId();

            bookingService.cancelBooking(b.getBookingId(), fCustId1);

            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement("SELECT status FROM bookings WHERE booking_id = ?")) {
                ps.setString(1, b.getBookingId());
                try (ResultSet rs = ps.executeQuery()) {
                    assertTrue(rs.next(), "Booking record must exist in DB");
                    assertEquals("CANCELLED", rs.getString("status"), "DB status must be CANCELLED");
                }
            }
        });

        // TEST 16: Booking header updated: cancellation_date is recorded
        runTest("16. Booking Header Updated: Cancellation Date Recorded", () -> {
            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement("SELECT cancellation_date FROM bookings WHERE booking_id = ?")) {
                ps.setString(1, seatReleaseBookingId[0]);
                try (ResultSet rs = ps.executeQuery()) {
                    assertTrue(rs.next(), "Booking record must exist");
                    assertNotNull(rs.getTimestamp("cancellation_date"), "cancellation_date must be populated");
                }
            }
        });

        // TEST 17: Booking header updated: refund_amount correctly saved to MySQL
        runTest("17. Booking Header Updated: Refund Amount Saved to MySQL", () -> {
            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement("SELECT refund_amount FROM bookings WHERE booking_id = ?")) {
                ps.setString(1, seatReleaseBookingId[0]);
                try (ResultSet rs = ps.executeQuery()) {
                    assertTrue(rs.next(), "Booking record must exist");
                    assertEquals(500.00, rs.getDouble("refund_amount"), 0.01, "refund_amount in MySQL must be 500.00");
                }
            }
        });

        // TEST 18: Reserved seats deleted from booking_seats table
        runTest("18. Reserved Seats Deleted from booking_seats Table", () -> {
            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM booking_seats WHERE booking_id = ?")) {
                ps.setString(1, seatReleaseBookingId[0]);
                try (ResultSet rs = ps.executeQuery()) {
                    assertTrue(rs.next(), "Result set must be valid");
                    assertEquals(0, rs.getInt(1), "booking_seats must contain 0 rows after cancellation");
                }
            }
        });

        // TEST 19: Reserved seats archived into cancelled_booking_seats table
        runTest("19. Reserved Seats Archived into cancelled_booking_seats Table", () -> {
            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement("SELECT seat_number FROM cancelled_booking_seats WHERE booking_id = ? ORDER BY seat_number ASC")) {
                ps.setString(1, seatReleaseBookingId[0]);
                List<String> archivedSeats = new ArrayList<>();
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        archivedSeats.add(rs.getString("seat_number"));
                    }
                }
                assertEquals(targetSeats, archivedSeats, "Archived seats must match originally booked seats");
            }
        });

        // TEST 20: Historical seats retrievable via UNION ALL query
        runTest("20. Historical Seats Preserved and Retrievable via UNION ALL", () -> {
            List<String> preservedSeats = bookingDAO.getBookingSeatsByBookingId(seatReleaseBookingId[0]);
            assertEquals(targetSeats, preservedSeats, "getBookingSeatsByBookingId must retrieve archived seats");
        });

        // TEST 21: Released seats become immediately re-bookable by another customer
        runTest("21. Released Seats Immediately Re-Bookable by Another Customer", () -> {
            // Customer 2 re-books the exact same seats E1, E2 that Customer 1 cancelled
            Booking rebooked = bookingService.bookTickets(fCustId2, "P6 Bob", fFutureShowId, targetSeats);
            createdBookingIds.add(rebooked.getBookingId());

            assertEquals("CONFIRMED", rebooked.getStatus(), "Re-booking previously cancelled seats must succeed");
            assertEquals(targetSeats, rebooked.getSeatNumbers(), "Re-booked seats must match requested seats");
        });

        // TEST 22: Unrelated bookings for same show remain completely unaffected
        runTest("22. Unrelated Bookings for Same Show Remain Completely Unaffected", () -> {
            Booking b2 = bookingDAO.getBookingById(sharedBooking2[0]);
            assertEquals("CONFIRMED", b2.getStatus(), "Unrelated booking status must still be CONFIRMED");
            assertEquals(List.of("B1", "B2"), b2.getSeatNumbers(), "Seats B1, B2 must remain intact");
        });

        // =====================================================================
        // SECTION D: ACID TRANSACTION SAFETY & ROLLBACK TESTING (TESTS 23 - 27)
        // =====================================================================
        System.out.println("\n--- SECTION D: ACID TRANSACTION SAFETY & ROLLBACK TESTING (TESTS 23 - 27) ---");

        // TEST 23: Atomic commit verification
        runTest("23. Atomic Commit: Header Update & Seat Archival Committed Together", () -> {
            Booking bAtomic = bookingService.bookTickets(fCustId1, "P6 Alice", fFutureShowId, List.of("F1"));
            createdBookingIds.add(bAtomic.getBookingId());

            bookingService.cancelBooking(bAtomic.getBookingId(), fCustId1);

            Booking verified = bookingDAO.getBookingById(bAtomic.getBookingId());
            assertEquals("CANCELLED", verified.getStatus(), "Status committed as CANCELLED");
            assertEquals(List.of("F1"), verified.getSeatNumbers(), "Seat F1 archived and preserved");
            assertEquals(250.0, verified.getRefundAmount(), 0.01, "Refund committed as 250.0");
        });

        // TEST 24: Forced failure during cancellation triggers full rollback
        runTest("24. Forced Failure During Cancellation Triggers Full Rollback", () -> {
            Booking bRollback = bookingService.bookTickets(fCustId1, "P6 Alice", fFutureShowId, List.of("F2"));
            createdBookingIds.add(bRollback.getBookingId());

            // Attempt cancellation with an illegal negative refund amount at DAO level
            assertThrows(IllegalArgumentException.class, () -> {
                bookingDAO.cancelBookingTransactional(bRollback.getBookingId(), fCustId1, -500.0);
            });
        });

        // TEST 25: Booking remains CONFIRMED and seats remain booked after rollback
        runTest("25. Booking Remains CONFIRMED and Seats Booked After Rollback", () -> {
            // Check that seat F2 is still in booking_seats and status is CONFIRMED
            Set<String> reserved = bookingDAO.getReservedSeatsForShow(fFutureShowId);
            assertTrue(reserved.contains("F2"), "Seat F2 must still be reserved after transaction abort");

            Booking b = bookingDAO.getBookingById(createdBookingIds.get(createdBookingIds.size() - 1));
            assertEquals("CONFIRMED", b.getStatus(), "Booking status must remain CONFIRMED");
            assertEquals(0.0, b.getRefundAmount(), 0.01, "Refund amount must remain 0.0");
        });

        // TEST 26: Concurrent cancellation race condition idempotency
        runTest("26. Concurrent Cancellation Race Condition Idempotency", () -> {
            Booking bRace = bookingService.bookTickets(fCustId1, "P6 Alice", fFutureShowId, List.of("G1"));
            createdBookingIds.add(bRace.getBookingId());

            // First cancellation succeeds
            boolean firstSuccess = bookingDAO.cancelBookingTransactional(bRace.getBookingId(), fCustId1, 250.0);
            assertTrue(firstSuccess, "First cancellation attempt must succeed");

            // Second concurrent attempt immediately fails
            assertThrows(SQLException.class, () -> {
                bookingDAO.cancelBookingTransactional(bRace.getBookingId(), fCustId1, 250.0);
            });
        });

        // TEST 27: Customer booking history consistency (Confirmed + Cancelled)
        runTest("27. Customer Booking History Consistency (Confirmed and Cancelled)", () -> {
            List<Booking> aliceBookings = bookingService.getCustomerBookings(fCustId1);
            assertTrue(aliceBookings.size() >= 2, "Alice should have multiple bookings");

            boolean hasConfirmed = aliceBookings.stream().anyMatch(b -> "CONFIRMED".equalsIgnoreCase(b.getStatus()));
            boolean hasCancelled = aliceBookings.stream().anyMatch(b -> "CANCELLED".equalsIgnoreCase(b.getStatus()));

            assertTrue(hasConfirmed, "Booking history must include CONFIRMED bookings");
            assertTrue(hasCancelled, "Booking history must include CANCELLED bookings");
        });

        // =====================================================================
        // SECTION E: ADMINISTRATIVE REPORTS & ANALYTICS (TESTS 28 - 33)
        // =====================================================================
        System.out.println("\n--- SECTION E: ADMINISTRATIVE REPORTS & ANALYTICS (TESTS 28 - 33) ---");

        // TEST 28: Executive KPIs summary
        runTest("28. Executive KPIs Summary Retrieval", () -> {
            SalesReportKPI kpis = reportService.getKPIs();
            assertNotNull(kpis, "KPIs object must not be null");
            assertTrue(kpis.getTotalConfirmedBookings() >= 0, "Confirmed count must be >= 0");
            assertTrue(kpis.getTotalCancelledBookings() >= 0, "Cancelled count must be >= 0");
            assertTrue(kpis.getGrossRevenue() >= 0.0, "Gross revenue must be >= 0.0");
            assertTrue(kpis.getTotalRefunds() >= 0.0, "Total refunds must be >= 0.0");
        });

        // TEST 29: Mathematical identity verification: Net = Gross - Refunds
        runTest("29. Mathematical Identity Verification: Net Revenue == Gross - Refunds", () -> {
            SalesReportKPI kpis = reportService.getKPIs();
            double expectedNet = BigDecimal.valueOf(kpis.getGrossRevenue())
                    .subtract(BigDecimal.valueOf(kpis.getTotalRefunds()))
                    .setScale(2, RoundingMode.HALF_UP)
                    .doubleValue();
            assertEquals(expectedNet, kpis.getNetRevenue(), 0.01, "Net revenue must exactly equal Gross - Refunds");
        });

        // TEST 30: Movie-wise sales report retrieval
        runTest("30. Movie-Wise Sales Report Retrieval", () -> {
            List<MovieSalesReport> reports = reportService.getMovieWiseSalesReport();
            assertNotNull(reports, "Movie sales reports list must not be null");
            assertTrue(!reports.isEmpty(), "Should contain at least one movie record");

            Optional<MovieSalesReport> optTestMovie = reports.stream()
                    .filter(r -> r.getMovieId() == fMovieId)
                    .findFirst();
            assertTrue(optTestMovie.isPresent(), "Test movie must be present in sales report");
        });

        // TEST 31: Movie-wise aggregation accuracy (no duplicate seat multiplication)
        runTest("31. Movie-Wise Aggregation Accuracy (No Cartesian Duplication)", () -> {
            List<MovieSalesReport> reports = reportService.getMovieWiseSalesReport();
            MovieSalesReport testMovieReport = reports.stream()
                    .filter(r -> r.getMovieId() == fMovieId)
                    .findFirst()
                    .orElse(null);

            assertNotNull(testMovieReport, "Report must exist");
            assertTrue(testMovieReport.getTicketsSold() >= testMovieReport.getConfirmedBookingsCount(),
                    "Tickets sold must be >= confirmed booking count");
        });

        // TEST 32: Show-wise occupancy report with safe division
        runTest("32. Show-Wise Occupancy Report with Safe Percentage Calculation", () -> {
            List<ShowOccupancyReport> reports = reportService.getShowWiseOccupancyReport();
            assertNotNull(reports, "Occupancy report list must not be null");

            Optional<ShowOccupancyReport> optShow = reports.stream()
                    .filter(r -> r.getShowId() == fFutureShowId)
                    .findFirst();
            assertTrue(optShow.isPresent(), "Future show must be present in occupancy report");

            ShowOccupancyReport rep = optShow.get();
            assertEquals(50, rep.getTotalCapacity(), "Capacity should be 50");
            assertEquals(rep.getTotalCapacity(), rep.getReservedSeats() + rep.getAvailableSeats(),
                    "Reserved + Available must equal Total Capacity");
            assertTrue(rep.getOccupancyPercentage() >= 0.0 && rep.getOccupancyPercentage() <= 100.0,
                    "Occupancy percentage must be between 0% and 100%");
        });

        // TEST 33: Date-wise sales report date-range filtering
        runTest("33. Date-Wise Sales Report Date-Range Filtering", () -> {
            LocalDate today = LocalDate.now();
            List<DailySalesReport> reports = reportService.getDateWiseSalesReport(today, today);
            assertNotNull(reports, "Daily sales report must not be null");

            for (DailySalesReport r : reports) {
                assertEquals(today, r.getReportDate(), "Report date must match queried date");
                assertTrue(r.getConfirmedBookingsCount() >= 0, "Confirmed count must be >= 0");
                assertTrue(r.getCancelledBookingsCount() >= 0, "Cancelled count must be >= 0");
            }
        });

        // =====================================================================
        // CLEANUP
        // =====================================================================
        System.out.println("\n[CLEANUP] Cleaning temporary test records ... ");
        try (Connection conn = DBConnection.getConnection()) {
            // Delete created bookings and their child seats (active and archived)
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

            // Delete test shows
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM shows WHERE show_id IN (?, ?)")) {
                ps.setInt(1, fFutureShowId);
                ps.setInt(2, fPastShowId);
                ps.executeUpdate();
            }

            // Delete test movie
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM movies WHERE movie_id = ?")) {
                ps.setInt(1, fMovieId);
                ps.executeUpdate();
            }

            // Delete test customers
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM users WHERE user_id IN (?, ?)")) {
                ps.setInt(1, fCustId1);
                ps.setInt(2, fCustId2);
                ps.executeUpdate();
            }
            System.out.println("DONE.");
        } catch (SQLException e) {
            System.err.println("[CLEANUP WARNING] Failed to clean test records: " + e.getMessage());
        }

        // =====================================================================
        // SUMMARY
        // =====================================================================
        System.out.println("\n=======================================================================");
        System.out.printf("  TOTAL PHASE 6 SCENARIOS TESTED : %d%n", totalTests);
        System.out.printf("  SCENARIOS PASSED               : %d%n", passedTests);
        System.out.printf("  SCENARIOS FAILED               : %d%n", (totalTests - passedTests));
        if (passedTests == totalTests) {
            System.out.println("  PHASE 6 STATUS                 : ALL 33 TESTS PASSED! [100%]");
        } else {
            System.out.println("  PHASE 6 STATUS                 : SOME TESTS FAILED!");
        }
        System.out.println("=======================================================================");

        if (passedTests != totalTests) {
            System.exit(1);
        }
    }

    // Helper runner and assertions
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
