package database;

import model.Booking;
import model.BookingSeat;

import java.sql.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * BookingDAO handles database operations for 'bookings' and 'booking_seats' tables.
 * 
 * Demonstrates:
 * - ACID Transaction Management with JDBC:
 *     * Connection.setAutoCommit(false)
 *     * Connection.commit()
 *     * Connection.rollback()
 * - Concurrency control using SELECT ... FOR UPDATE (pessimistic locking) and
 *   handling MySQL 1062 duplicate key constraint violations (uk_show_seat).
 * - Multi-table relational persistence across parent and child tables.
 * - Retrieving relational data through PreparedStatements and mapping to Java Collections.
 */
public class BookingDAO {

    /**
     * Atomically creates a Booking and its associated BookingSeat records in a single JDBC transaction.
     * Enforces all ACID properties:
     * - Atomicity: Either the booking header AND all seat rows are saved, or nothing is saved.
     * - Consistency: The show must exist, and the unique constraint uk_show_seat must not be violated.
     * - Isolation: Row-level lock on the show table prevents concurrent transactions from corrupting counts.
     * - Durability: Once committed, the booking records are permanently written to MySQL InnoDB tables.
     * 
     * @param booking Booking entity to persist
     * @param seatNumbers List of seat identifiers (e.g. ["A1", "A2"])
     * @return true if successfully committed, false otherwise
     * @throws SQLException if a database error or duplicate seat constraint violation occurs
     */
    public boolean createBookingTransactional(Booking booking, List<String> seatNumbers) throws SQLException {
        if (booking == null) {
            throw new IllegalArgumentException("Cannot save a null booking.");
        }
        if (seatNumbers == null || seatNumbers.isEmpty()) {
            throw new IllegalArgumentException("Selected seat list cannot be empty.");
        }

        // Validate and normalize seat numbers upfront so partial headers are never inserted
        Set<String> normalizedSeats = new LinkedHashSet<>();
        for (String seat : seatNumbers) {
            if (seat == null || seat.trim().isEmpty()) {
                throw new IllegalArgumentException("Seat number in selection cannot be null or blank.");
            }
            String cleanSeat = seat.trim().toUpperCase();
            if (!normalizedSeats.add(cleanSeat)) {
                throw new IllegalArgumentException("Duplicate seat '" + cleanSeat + "' in booking request.");
            }
        }

        String checkShowSql = "SELECT show_id, total_seats, ticket_price FROM shows WHERE show_id = ? FOR UPDATE";
        String checkExistingSeatSql = "SELECT seat_number FROM booking_seats WHERE show_id = ? AND seat_number = ?";
        String insertBookingSql = "INSERT INTO bookings (booking_id, user_id, show_id, total_amount, status) VALUES (?, ?, ?, ?, ?)";
        String insertSeatSql = "INSERT INTO booking_seats (booking_id, show_id, seat_number) VALUES (?, ?, ?)";

        Connection conn = null;
        boolean originalAutoCommit = true;
        boolean committed = false;

        try {
            conn = DBConnection.getConnection();
            originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false); // BEGIN TRANSACTION

            // Step 1: Pessimistic locking of the show row to serialize concurrent bookings for the same show
            try (PreparedStatement psShow = conn.prepareStatement(checkShowSql)) {
                psShow.setInt(1, booking.getShowId());
                try (ResultSet rs = psShow.executeQuery()) {
                    if (!rs.next()) {
                        throw new SQLException("Show #" + booking.getShowId() + " does not exist.");
                    }
                }
            }

            // Step 2: Pre-check whether any of the requested seats are already booked
            try (PreparedStatement psCheck = conn.prepareStatement(checkExistingSeatSql)) {
                for (String seat : normalizedSeats) {
                    psCheck.setInt(1, booking.getShowId());
                    psCheck.setString(2, seat);
                    try (ResultSet rs = psCheck.executeQuery()) {
                        if (rs.next()) {
                            // Throw duplicate key exception (Error code 1062)
                            throw new SQLException("Seat '" + seat + "' has already been booked by another customer for this show.", "23000", 1062);
                        }
                    }
                }
            }

            // Step 3: Insert the parent booking record
            try (PreparedStatement psBooking = conn.prepareStatement(insertBookingSql)) {
                psBooking.setString(1, booking.getBookingId());
                psBooking.setInt(2, booking.getUserId());
                psBooking.setInt(3, booking.getShowId());
                psBooking.setDouble(4, booking.getTotalAmount());
                psBooking.setString(5, booking.getStatus() != null ? booking.getStatus() : "CONFIRMED");

                int affected = psBooking.executeUpdate();
                if (affected <= 0) {
                    throw new SQLException("Failed to insert booking header record.");
                }
            }

            // Step 4: Insert child seat reservation rows into booking_seats
            try (PreparedStatement psSeat = conn.prepareStatement(insertSeatSql)) {
                for (String seat : normalizedSeats) {
                    psSeat.setString(1, booking.getBookingId());
                    psSeat.setInt(2, booking.getShowId());
                    psSeat.setString(3, seat);
                    psSeat.executeUpdate();
                }
            }

            // Step 5: If all statements succeeded without error, commit transaction
            conn.commit(); // COMMIT TRANSACTION
            committed = true;
            return true;

        } catch (SQLException e) {
            if (conn != null) {
                try {
                    conn.rollback(); // ROLLBACK TRANSACTION
                } catch (SQLException rollbackEx) {
                    System.err.println("[BookingDAO ERROR] Rollback failure: " + rollbackEx.getMessage());
                }
            }
            throw e; // Propagate exception to caller
        } finally {
            if (conn != null) {
                try {
                    if (!committed) {
                        try {
                            conn.rollback();
                        } catch (SQLException rollbackEx) {
                            System.err.println("[BookingDAO ERROR] Rollback failure in cleanup: " + rollbackEx.getMessage());
                        }
                    }
                    conn.setAutoCommit(originalAutoCommit); // Restore original auto-commit state
                } catch (SQLException restoreEx) {
                    System.err.println("[BookingDAO ERROR] Error restoring auto-commit: " + restoreEx.getMessage());
                } finally {
                    try {
                        conn.close();
                    } catch (SQLException closeEx) {
                        System.err.println("[BookingDAO ERROR] Error closing connection: " + closeEx.getMessage());
                    }
                }
            }
        }
    }

    /**
     * Backward-compatible delegation to createBookingTransactional.
     */
    public boolean createBooking(Booking booking, List<String> seatNumbers) throws SQLException {
        return createBookingTransactional(booking, seatNumbers);
    }

    /**
     * Retrieves all reserved seat numbers for a specific screening session.
     * Stored in a HashSet for O(1) membership lookups.
     * 
     * @param showId Show identifier
     * @return Set of reserved seat codes (e.g. ["A1", "A2"])
     * @throws SQLException if a database error occurs
     */
    public Set<String> getReservedSeatsForShow(int showId) throws SQLException {
        Set<String> reservedSeats = new HashSet<>();
        if (showId <= 0) return reservedSeats;

        String sql = "SELECT seat_number FROM booking_seats WHERE show_id = ? ORDER BY seat_number ASC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, showId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    reservedSeats.add(rs.getString("seat_number"));
                }
            }
        }
        return reservedSeats;
    }

    /**
     * Counts the total number of reserved seats for a show.
     * 
     * @param showId Show identifier
     * @return Number of reserved seats
     * @throws SQLException if a database error occurs
     */
    public int getReservedSeatCountForShow(int showId) throws SQLException {
        if (showId <= 0) return 0;
        String sql = "SELECT COUNT(*) FROM booking_seats WHERE show_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, showId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        }
        return 0;
    }

    /**
     * Adds an individual seat hold directly to booking_seats.
     * Useful for isolated unit and constraint testing.
     * 
     * @param seat BookingSeat entity
     * @return true if inserted, false otherwise
     * @throws SQLException if unique constraint (show_id, seat_number) is violated
     */
    public boolean addBookingSeat(BookingSeat seat) throws SQLException {
        if (seat == null) {
            throw new IllegalArgumentException("Cannot insert a null booking seat.");
        }

        String sql = "INSERT INTO booking_seats (booking_id, show_id, seat_number) VALUES (?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, seat.getBookingId());
            ps.setInt(2, seat.getShowId());
            ps.setString(3, seat.getSeatNumber().trim().toUpperCase());

            int affected = ps.executeUpdate();
            if (affected > 0) {
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) {
                        seat.setBookingSeatId(rs.getInt(1));
                    }
                }
                return true;
            }
            return false;
        }
    }

    /**
     * Retrieves a booking by its primary key Booking ID.
     * 
     * @param bookingId Unique booking identifier (e.g. "B1001")
     * @return Booking object or null if not found
     * @throws SQLException if a database error occurs
     */
    public Booking getBookingById(String bookingId) throws SQLException {
        if (bookingId == null) return null;

        String sql = "SELECT b.booking_id, b.user_id, u.name AS customer_name, b.show_id, m.title AS movie_title, " +
                     "s.show_date, s.show_time, s.screen_number, s.ticket_price, b.total_amount, " +
                     "b.booking_date, b.status, b.cancellation_date, b.refund_amount " +
                     "FROM bookings b " +
                     "JOIN users u ON b.user_id = u.user_id " +
                     "JOIN shows s ON b.show_id = s.show_id " +
                     "JOIN movies m ON s.movie_id = m.movie_id " +
                     "WHERE LOWER(b.booking_id) = LOWER(?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, bookingId.trim());

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Booking booking = extractBookingFromResultSet(rs);
                    booking.setSeatNumbers(getBookingSeatsByBookingId(conn, booking.getBookingId()));
                    return booking;
                }
            }
        }
        return null;
    }

    /**
     * Retrieves all bookings placed by a specific customer.
     * 
     * @param customerId User ID of the customer
     * @return List of Booking objects
     * @throws SQLException if a database error occurs
     */
    public List<Booking> getBookingsByCustomerId(int customerId) throws SQLException {
        List<Booking> list = new ArrayList<>();
        if (customerId <= 0) return list;

        String sql = "SELECT b.booking_id, b.user_id, u.name AS customer_name, b.show_id, m.title AS movie_title, " +
                     "s.show_date, s.show_time, s.screen_number, s.ticket_price, b.total_amount, " +
                     "b.booking_date, b.status, b.cancellation_date, b.refund_amount " +
                     "FROM bookings b " +
                     "JOIN users u ON b.user_id = u.user_id " +
                     "JOIN shows s ON b.show_id = s.show_id " +
                     "JOIN movies m ON s.movie_id = m.movie_id " +
                     "WHERE b.user_id = ? " +
                     "ORDER BY b.booking_date DESC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, customerId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Booking booking = extractBookingFromResultSet(rs);
                    booking.setSeatNumbers(getBookingSeatsByBookingId(conn, booking.getBookingId()));
                    list.add(booking);
                }
            }
        }
        return list;
    }

    /**
     * Retrieves all bookings in the system across all customers (for administrative review).
     * 
     * @return List of all Booking objects
     * @throws SQLException if a database error occurs
     */
    public List<Booking> getAllBookings() throws SQLException {
        List<Booking> list = new ArrayList<>();

        String sql = "SELECT b.booking_id, b.user_id, u.name AS customer_name, b.show_id, m.title AS movie_title, " +
                     "s.show_date, s.show_time, s.screen_number, s.ticket_price, b.total_amount, " +
                     "b.booking_date, b.status, b.cancellation_date, b.refund_amount " +
                     "FROM bookings b " +
                     "JOIN users u ON b.user_id = u.user_id " +
                     "JOIN shows s ON b.show_id = s.show_id " +
                     "JOIN movies m ON s.movie_id = m.movie_id " +
                     "ORDER BY b.booking_date DESC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                Booking booking = extractBookingFromResultSet(rs);
                booking.setSeatNumbers(getBookingSeatsByBookingId(conn, booking.getBookingId()));
                list.add(booking);
            }
        }
        return list;
    }

    /**
     * Retrieves all bookings with a specific status ("CONFIRMED" or "CANCELLED").
     * 
     * @param status Target status string
     * @return List of matching Booking objects
     * @throws SQLException if a database error occurs
     */
    public List<Booking> getBookingsByStatus(String status) throws SQLException {
        List<Booking> list = new ArrayList<>();
        if (status == null || status.trim().isEmpty()) return list;

        String sql = "SELECT b.booking_id, b.user_id, u.name AS customer_name, b.show_id, m.title AS movie_title, " +
                     "s.show_date, s.show_time, s.screen_number, s.ticket_price, b.total_amount, " +
                     "b.booking_date, b.status, b.cancellation_date, b.refund_amount " +
                     "FROM bookings b " +
                     "JOIN users u ON b.user_id = u.user_id " +
                     "JOIN shows s ON b.show_id = s.show_id " +
                     "JOIN movies m ON s.movie_id = m.movie_id " +
                     "WHERE UPPER(b.status) = UPPER(?) " +
                     "ORDER BY b.booking_date DESC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, status.trim().toUpperCase());

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Booking booking = extractBookingFromResultSet(rs);
                    booking.setSeatNumbers(getBookingSeatsByBookingId(conn, booking.getBookingId()));
                    list.add(booking);
                }
            }
        }
        return list;
    }

    /**
     * Retrieves all confirmed bookings.
     */
    public List<Booking> getConfirmedBookings() throws SQLException {
        return getBookingsByStatus("CONFIRMED");
    }

    /**
     * Retrieves all cancelled bookings.
     */
    public List<Booking> getCancelledBookings() throws SQLException {
        return getBookingsByStatus("CANCELLED");
    }

    /**
     * Retrieves the list of seat codes reserved under a specific booking.
     * Uses UNION ALL across active 'booking_seats' and archived 'cancelled_booking_seats'
     * so that historical seat information is preserved even after cancellation.
     * 
     * @param bookingId Booking identifier
     * @return List of seat code strings (e.g. ["A1", "A2"])
     * @throws SQLException if a database error occurs
     */
    public List<String> getBookingSeatsByBookingId(String bookingId) throws SQLException {
        if (bookingId == null || bookingId.trim().isEmpty()) return new ArrayList<>();

        try (Connection conn = DBConnection.getConnection()) {
            return getBookingSeatsByBookingId(conn, bookingId);
        }
    }

    private List<String> getBookingSeatsByBookingId(Connection conn, String bookingId) throws SQLException {
        List<String> seats = new ArrayList<>();
        if (bookingId == null || bookingId.trim().isEmpty()) return seats;

        String sql = "SELECT seat_number FROM (" +
                     "    SELECT seat_number FROM booking_seats WHERE LOWER(booking_id) = LOWER(?)" +
                     "    UNION ALL " +
                     "    SELECT seat_number FROM cancelled_booking_seats WHERE LOWER(booking_id) = LOWER(?)" +
                     ") combined_seats ORDER BY seat_number ASC";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, bookingId.trim());
            ps.setString(2, bookingId.trim());

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    seats.add(rs.getString("seat_number"));
                }
            }
        }
        return seats;
    }

    /**
     * Atomically cancels a customer's booking within an ACID-compliant JDBC transaction.
     * Enforces:
     * - Atomicity: Either all steps (row lock, seat migration, status update) succeed or all roll back.
     * - Consistency: Moves reserved seats to cancelled_booking_seats so uk_show_seat is freed immediately.
     * - Isolation: Row-level lock via SELECT ... FOR UPDATE prevents race conditions.
     * - Durability: Cancellation record and refunded amount permanently saved to MySQL.
     * 
     * @param bookingId Booking identifier to cancel
     * @param userId ID of the requesting user (if > 0, ownership check is strictly enforced)
     * @param refundAmount Amount calculated for refund
     * @return true if successfully cancelled and committed
     * @throws SQLException if a database error occurs or unauthorized cancellation attempted
     */
    public boolean cancelBookingTransactional(String bookingId, int userId, double refundAmount) throws SQLException {
        if (bookingId == null || bookingId.trim().isEmpty()) {
            throw new IllegalArgumentException("Booking ID cannot be blank.");
        }
        if (refundAmount < 0.0) {
            throw new IllegalArgumentException("Refund amount cannot be negative.");
        }

        String lockBookingSql = "SELECT booking_id, user_id, show_id, total_amount, status FROM bookings WHERE LOWER(booking_id) = LOWER(?) FOR UPDATE";
        String selectSeatsSql = "SELECT show_id, seat_number FROM booking_seats WHERE LOWER(booking_id) = LOWER(?)";
        String archiveSeatSql = "INSERT INTO cancelled_booking_seats (booking_id, show_id, seat_number) VALUES (?, ?, ?)";
        String deleteSeatsSql = "DELETE FROM booking_seats WHERE LOWER(booking_id) = LOWER(?)";
        String updateBookingSql = "UPDATE bookings SET status = 'CANCELLED', cancellation_date = CURRENT_TIMESTAMP, refund_amount = ? WHERE LOWER(booking_id) = LOWER(?)";

        Connection conn = null;
        boolean originalAutoCommit = true;
        boolean committed = false;

        try {
            conn = DBConnection.getConnection();
            originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false); // BEGIN TRANSACTION

            // Step 1: Pessimistic row locking on bookings table
            String canonicalBookingId;
            int bookingUserId;
            String currentStatus;
            int showId;
            try (PreparedStatement psLock = conn.prepareStatement(lockBookingSql)) {
                psLock.setString(1, bookingId.trim());
                try (ResultSet rs = psLock.executeQuery()) {
                    if (!rs.next()) {
                        throw new SQLException("Booking '" + bookingId + "' not found.");
                    }
                    canonicalBookingId = rs.getString("booking_id");
                    bookingUserId = rs.getInt("user_id");
                    showId = rs.getInt("show_id");
                    currentStatus = rs.getString("status");
                }
            }

            // Step 2: Ownership verification (if customer ID provided > 0)
            if (userId > 0 && bookingUserId != userId) {
                throw new SQLException("Unauthorized: Customer #" + userId + " cannot cancel booking '" + bookingId + "' belonging to customer #" + bookingUserId + ".");
            }

            // Step 3: Status check - cannot cancel an already cancelled booking
            if ("CANCELLED".equalsIgnoreCase(currentStatus)) {
                throw new SQLException("Booking '" + bookingId + "' is already cancelled.");
            }

            // Step 4: Retrieve currently held seats from booking_seats
            List<String> seatsToArchive = new ArrayList<>();
            try (PreparedStatement psSeats = conn.prepareStatement(selectSeatsSql)) {
                psSeats.setString(1, canonicalBookingId);
                try (ResultSet rs = psSeats.executeQuery()) {
                    while (rs.next()) {
                        seatsToArchive.add(rs.getString("seat_number"));
                    }
                }
            }

            // Step 5: Archive seats into cancelled_booking_seats
            if (!seatsToArchive.isEmpty()) {
                try (PreparedStatement psArchive = conn.prepareStatement(archiveSeatSql)) {
                    for (String seatNum : seatsToArchive) {
                        psArchive.setString(1, canonicalBookingId);
                        psArchive.setInt(2, showId);
                        psArchive.setString(3, seatNum);
                        psArchive.executeUpdate();
                    }
                }
            }

            // Step 6: Delete seats from booking_seats to release the unique constraint (show_id, seat_number)
            try (PreparedStatement psDelete = conn.prepareStatement(deleteSeatsSql)) {
                psDelete.setString(1, canonicalBookingId);
                psDelete.executeUpdate();
            }

            // Step 7: Update booking status, cancellation date, and refund amount
            try (PreparedStatement psUpdate = conn.prepareStatement(updateBookingSql)) {
                psUpdate.setDouble(1, refundAmount);
                psUpdate.setString(2, canonicalBookingId);
                int rowsUpdated = psUpdate.executeUpdate();
                if (rowsUpdated <= 0) {
                    throw new SQLException("Failed to update booking status for '" + bookingId + "'.");
                }
            }

            // Step 8: Commit transaction
            conn.commit(); // COMMIT
            committed = true;
            return true;

        } catch (SQLException e) {
            if (conn != null) {
                try {
                    conn.rollback(); // ROLLBACK on error
                } catch (SQLException rbEx) {
                    System.err.println("[BookingDAO ERROR] Rollback failure: " + rbEx.getMessage());
                }
            }
            throw e;
        } finally {
            if (conn != null) {
                try {
                    if (!committed) {
                        try {
                            conn.rollback();
                        } catch (SQLException rbEx) {
                            System.err.println("[BookingDAO ERROR] Rollback failure in cleanup: " + rbEx.getMessage());
                        }
                    }
                    conn.setAutoCommit(originalAutoCommit);
                } catch (SQLException restoreEx) {
                    System.err.println("[BookingDAO ERROR] Error restoring auto-commit: " + restoreEx.getMessage());
                } finally {
                    try {
                        conn.close();
                    } catch (SQLException closeEx) {
                        System.err.println("[BookingDAO ERROR] Error closing connection: " + closeEx.getMessage());
                    }
                }
            }
        }
    }

    private Booking extractBookingFromResultSet(ResultSet rs) throws SQLException {
        java.sql.Date sqlDate = rs.getDate("show_date");
        java.sql.Time sqlTime = rs.getTime("show_time");
        LocalDate localDate = (sqlDate != null) ? sqlDate.toLocalDate() : null;
        LocalTime localTime = (sqlTime != null) ? sqlTime.toLocalTime() : null;

        return new Booking(
                rs.getString("booking_id"),
                rs.getInt("user_id"),
                rs.getString("customer_name"),
                rs.getInt("show_id"),
                rs.getString("movie_title"),
                localDate,
                localTime,
                rs.getInt("screen_number"),
                new ArrayList<>(),
                rs.getDouble("ticket_price"),
                rs.getDouble("total_amount"),
                rs.getTimestamp("booking_date"),
                rs.getString("status"),
                rs.getTimestamp("cancellation_date"),
                rs.getDouble("refund_amount")
        );
    }
}
