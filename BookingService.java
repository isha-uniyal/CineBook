package service;

import database.BookingDAO;
import database.ShowDAO;
import model.Booking;
import model.Show;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * BookingService coordinates ticket reservation business workflows, financial calculations,
 * and delegates atomic persistence to the BookingDAO.
 * 
 * Demonstrates:
 * - Service Layer Architecture.
 * - Concurrency control & transactional error translation.
 * - Financial calculation precision using BigDecimal / rounding.
 * - Defensive validation of customer session, show status, and seat availability.
 */
public class BookingService {
    private static final AtomicInteger BOOKING_SEQ = new AtomicInteger(ThreadLocalRandom.current().nextInt(1000, 10000));

    private final BookingDAO bookingDAO;
    private final ShowDAO showDAO;
    private final SeatService seatService;

    public BookingService() {
        this.bookingDAO = new BookingDAO();
        this.showDAO = new ShowDAO();
        this.seatService = new SeatService();
    }

    public BookingService(BookingDAO bookingDAO, ShowDAO showDAO, SeatService seatService) {
        this.bookingDAO = (bookingDAO != null) ? bookingDAO : new BookingDAO();
        this.showDAO = (showDAO != null) ? showDAO : new ShowDAO();
        this.seatService = (seatService != null) ? seatService : new SeatService();
    }

    /**
     * Generates a collision-resistant, concurrency-safe Booking ID.
     * Fits cleanly within VARCHAR(20) schema column length.
     * Format: "B" + 9-digit epoch slice + 4-digit random number (Total: 14 chars).
     * 
     * @return Generated booking identifier (e.g. "B1732501234567")
     */
    public static String generateBookingId() {
        long timeSlice = System.currentTimeMillis() % 1000000000L;
        int seqSuffix = 1000 + Math.floorMod(BOOKING_SEQ.getAndIncrement(), 9000);
        return "B" + timeSlice + seqSuffix;
    }

    /**
     * Calculates the total ticket price with 2-decimal financial precision.
     * 
     * @param seatCount Number of seats booked
     * @param ticketPrice Price per ticket
     * @return Total monetary amount in INR
     */
    public double calculateTotalPrice(int seatCount, double ticketPrice) {
        if (seatCount <= 0) {
            throw new IllegalArgumentException("Seat count must be positive.");
        }
        if (ticketPrice < 0.0) {
            throw new IllegalArgumentException("Ticket price cannot be negative.");
        }

        BigDecimal count = BigDecimal.valueOf(seatCount);
        BigDecimal price = BigDecimal.valueOf(ticketPrice);
        return count.multiply(price).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    /**
     * Retrieves the set of reserved seats for a show directly from MySQL.
     * 
     * @param showId Show identifier
     * @return Set of reserved seat strings
     */
    public Set<String> getReservedSeats(int showId) {
        try {
            return bookingDAO.getReservedSeatsForShow(showId);
        } catch (SQLException e) {
            System.err.println("[BookingService ERROR] Failed to fetch reserved seats: " + e.getMessage());
            return new HashSet<>();
        }
    }

    /**
     * Executes the complete customer ticket booking workflow:
     * 1. Validates customer session and inputs.
     * 2. Verifies the show exists and has not already taken place.
     * 3. Validates that requested seats are valid and within show bounds.
     * 4. Ensures no duplicate seat selections exist.
     * 5. Checks against currently booked seats in MySQL.
     * 6. Calculates total price.
     * 7. Generates a unique Booking ID.
     * 8. Executes atomic JDBC transaction in BookingDAO.
     * 
     * @param userId Authenticated customer user ID
     * @param customerName Customer name
     * @param showId Target show ID
     * @param selectedSeats List of seat codes (e.g. ["A1", "A2"])
     * @return Created and confirmed Booking entity
     */
    public Booking bookTickets(int userId, String customerName, int showId, List<String> selectedSeats) {
        // 1. Session and identity validation
        if (userId <= 0) {
            throw new IllegalArgumentException("Invalid customer session. Please login to book tickets.");
        }
        if (showId <= 0) {
            throw new IllegalArgumentException("Invalid show ID.");
        }

        // 2. Show existence and schedule validation
        Show show;
        try {
            show = showDAO.getShowById(showId);
        } catch (SQLException e) {
            throw new RuntimeException("Database error verifying show: " + e.getMessage(), e);
        }

        if (show == null) {
            throw new IllegalArgumentException("Cannot book tickets: Show #" + showId + " does not exist.");
        }

        LocalDateTime showDateTime = LocalDateTime.of(show.getShowDate(), show.getShowTime());
        if (showDateTime.isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Cannot book tickets for a screening that has already ended or started (" +
                    show.getFormattedDate() + " " + show.getFormattedTime() + ").");
        }

        // 3. Seat selection validation
        if (selectedSeats == null || selectedSeats.isEmpty()) {
            throw new IllegalArgumentException("Please select at least one seat to book.");
        }

        // Check for duplicates within selection (preserve order)
        Set<String> uniqueSeats = new LinkedHashSet<>();
        for (String seat : selectedSeats) {
            if (seat == null || seat.trim().isEmpty()) {
                throw new IllegalArgumentException("Invalid empty seat code in selection.");
            }
            String clean = seat.trim().toUpperCase();
            if (!seatService.isValidSeatCode(clean, show.getTotalSeats())) {
                throw new IllegalArgumentException("Seat '" + clean + "' is out of range for this theatre screen.");
            }
            if (!uniqueSeats.add(clean)) {
                throw new IllegalArgumentException("Duplicate seat '" + clean + "' in selection request.");
            }
        }

        // 4. Pre-check against currently reserved seats in MySQL
        Set<String> alreadyBooked = getReservedSeats(showId);
        for (String seat : uniqueSeats) {
            if (alreadyBooked.contains(seat)) {
                throw new IllegalArgumentException("Seat '" + seat + "' is already booked. Please choose an available seat.");
            }
        }

        // 5. Financial calculation
        double totalAmount = calculateTotalPrice(uniqueSeats.size(), show.getTicketPrice());

        // 6. Construct Booking entity
        String bookingId = generateBookingId();
        List<String> seatsList = new ArrayList<>(uniqueSeats);
        Booking booking = new Booking(
                bookingId,
                userId,
                (customerName != null ? customerName : "Customer #" + userId),
                showId,
                show.getMovieTitle(),
                show.getShowDate(),
                show.getShowTime(),
                show.getScreenNumber(),
                seatsList,
                show.getTicketPrice(),
                totalAmount,
                new Timestamp(System.currentTimeMillis()),
                "CONFIRMED"
        );

        // 7. Persist atomically via JDBC transaction
        try {
            boolean success = bookingDAO.createBookingTransactional(booking, seatsList);
            if (!success) {
                throw new RuntimeException("Booking transaction failed to complete.");
            }
            return booking;
        } catch (SQLException e) {
            // Check for MySQL 1062 duplicate key on uk_show_seat (race condition detection)
            if (e.getErrorCode() == 1062 || (e.getMessage() != null && e.getMessage().toLowerCase().contains("duplicate"))) {
                throw new IllegalStateException("One or more of your selected seats were just booked by another customer! " +
                        "Please refresh the seat layout and try again.");
            }
            throw new RuntimeException("Database error during booking transaction: " + e.getMessage(), e);
        }
    }

    /**
     * Retrieves all bookings made by a specific customer.
     * 
     * @param userId Customer ID
     * @return List of Booking objects
     */
    public List<Booking> getCustomerBookings(int userId) {
        if (userId <= 0) return new ArrayList<>();
        try {
            return bookingDAO.getBookingsByCustomerId(userId);
        } catch (SQLException e) {
            System.err.println("[BookingService ERROR] Failed to fetch customer bookings: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * Retrieves a booking by its Booking ID.
     */
    public Booking getBookingById(String bookingId) {
        try {
            return bookingDAO.getBookingById(bookingId);
        } catch (SQLException e) {
            System.err.println("[BookingService ERROR] Failed to fetch booking: " + e.getMessage());
            return null;
        }
    }

    /**
     * Retrieves all bookings across the entire system (for administrative review).
     */
    public List<Booking> getAllBookings() {
        try {
            return bookingDAO.getAllBookings();
        } catch (SQLException e) {
            System.err.println("[BookingService ERROR] Failed to fetch all bookings: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * Retrieves all bookings with a given status ("CONFIRMED" or "CANCELLED").
     */
    public List<Booking> getBookingsByStatus(String status) {
        try {
            return bookingDAO.getBookingsByStatus(status);
        } catch (SQLException e) {
            System.err.println("[BookingService ERROR] Failed to fetch bookings by status: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * Retrieves all currently confirmed bookings across all customers.
     */
    public List<Booking> getConfirmedBookings() {
        return getBookingsByStatus("CONFIRMED");
    }

    /**
     * Retrieves all cancelled bookings across all customers.
     */
    public List<Booking> getCancelledBookings() {
        return getBookingsByStatus("CANCELLED");
    }

    /**
     * Evaluates whether a booking is eligible for cancellation.
     * Policy:
     * - Booking must exist and have status "CONFIRMED".
     * - The show start time must be in the future (show start > current time).
     * 
     * @param booking Booking to evaluate
     * @return true if eligible for cancellation, false otherwise
     */
    public boolean isCancellationAllowed(Booking booking) {
        if (booking == null) {
            return false;
        }
        if (!"CONFIRMED".equalsIgnoreCase(booking.getStatus())) {
            return false;
        }

        LocalDate showDate = booking.getShowDate();
        LocalTime showTime = booking.getShowTime();

        // If show date/time was not populated in booking, load from ShowDAO
        if (showDate == null || showTime == null) {
            try {
                Show show = showDAO.getShowById(booking.getShowId());
                if (show != null) {
                    showDate = show.getShowDate();
                    showTime = show.getShowTime();
                } else {
                    return false;
                }
            } catch (SQLException e) {
                return false;
            }
        }

        LocalDateTime showDateTime = LocalDateTime.of(showDate, showTime);
        return showDateTime.isAfter(LocalDateTime.now());
    }

    /**
     * Calculates the refund amount for a booking.
     * Under CineBook university policy:
     * - 100% full refund if cancelled before the show starts.
     * - 0.00 refund if the show has already started or booking is already cancelled.
     * 
     * @param booking Booking to calculate refund for
     * @return BigDecimal refund amount scaled to 2 decimal places
     */
    public BigDecimal calculateRefund(Booking booking) {
        if (booking == null || !isCancellationAllowed(booking)) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(booking.getTotalAmount()).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Coordinates the complete ticket cancellation workflow:
     * 1. Validates inputs and retrieves booking record.
     * 2. Verifies ownership (if userId > 0).
     * 3. Verifies that the booking is currently CONFIRMED.
     * 4. Verifies that the show has not started yet.
     * 5. Calculates exact refund using BigDecimal.
     * 6. Delegates atomic cancellation transaction to BookingDAO.
     * 7. Returns the refreshed, cancelled Booking object.
     * 
     * @param bookingId Booking identifier (e.g. "B1001")
     * @param userId Requesting user's ID (enforces ownership if > 0)
     * @return Updated Booking entity reflecting CANCELLED status and refund
     */
    public Booking cancelBooking(String bookingId, int userId) {
        if (bookingId == null || bookingId.trim().isEmpty()) {
            throw new IllegalArgumentException("Booking ID cannot be blank.");
        }

        Booking booking;
        try {
            booking = bookingDAO.getBookingById(bookingId.trim());
        } catch (SQLException e) {
            throw new RuntimeException("Database error retrieving booking: " + e.getMessage(), e);
        }

        if (booking == null) {
            throw new IllegalArgumentException("Booking not found with ID: " + bookingId);
        }

        // Ownership check
        if (userId > 0 && booking.getUserId() != userId) {
            throw new IllegalArgumentException("Unauthorized: You can only cancel your own bookings.");
        }

        // Already cancelled check
        if ("CANCELLED".equalsIgnoreCase(booking.getStatus())) {
            throw new IllegalStateException("Booking '" + bookingId + "' has already been cancelled.");
        }

        // Time / schedule check
        if (!isCancellationAllowed(booking)) {
            throw new IllegalStateException("Cannot cancel ticket: The show has already started or taken place (" +
                    booking.getFormattedDate() + " " + booking.getFormattedTime() + ").");
        }

        // Calculate refund
        BigDecimal refundAmount = calculateRefund(booking);

        // Execute atomic transaction in DAO
        try {
            boolean success = bookingDAO.cancelBookingTransactional(booking.getBookingId(), userId, refundAmount.doubleValue());
            if (!success) {
                throw new RuntimeException("Cancellation transaction failed to complete.");
            }
            return bookingDAO.getBookingById(booking.getBookingId());
        } catch (SQLException e) {
            throw new RuntimeException("Database error during cancellation: " + e.getMessage(), e);
        }
    }

    /**
     * Generates a decorative ASCII cancellation confirmation receipt.
     * 
     * @param booking Cancelled Booking object
     * @param refundAmount BigDecimal refund amount
     * @return Formatted multi-line receipt string
     */
    public String generateCancellationReceipt(Booking booking, BigDecimal refundAmount) {
        if (booking == null) return "";
        StringBuilder sb = new StringBuilder();
        sb.append("\n========================================================\n");
        sb.append("             CINEBOOK TICKET CANCELLATION               \n");
        sb.append("========================================================\n");
        sb.append(String.format("  Booking ID         : %s%n", booking.getBookingId()));
        sb.append(String.format("  Customer Name      : %s%n", booking.getCustomerName()));
        sb.append(String.format("  Movie Title        : %s%n", booking.getMovieTitle()));
        sb.append(String.format("  Screening Date     : %s%n", booking.getFormattedDate()));
        sb.append(String.format("  Screening Time     : %s%n", booking.getFormattedTime()));
        sb.append(String.format("  Screen Number      : Screen %d%n", booking.getScreenNumber()));
        sb.append(String.format("  Released Seats     : %s%n", booking.getSeatsCommaSeparated()));
        sb.append(String.format("  Original Amount    : Rs. %.2f%n", booking.getTotalAmount()));
        sb.append(String.format("  Refund Amount      : Rs. %.2f [100%% REFUND]%n", refundAmount.doubleValue()));
        sb.append(String.format("  Cancellation Date  : %s%n", booking.getFormattedCancellationDate()));
        sb.append(String.format("  Booking Status     : %s%n", booking.getStatus()));
        sb.append("========================================================\n");
        sb.append("  Your refund will be credited to your original payment \n");
        sb.append("  method within 2-3 business days.                      \n");
        sb.append("========================================================\n");
        return sb.toString();
    }

    /**
     * Generates a decorative ASCII receipt banner for a confirmed booking.
     * 
     * @param booking Confirmed Booking object
     * @return Formatted multi-line receipt string
     */
    public String generateTicketReceipt(Booking booking) {
        if (booking == null) return "";
        StringBuilder sb = new StringBuilder();
        sb.append("\n========================================================\n");
        sb.append("               CINEBOOK BOOKING CONFIRMATION            \n");
        sb.append("========================================================\n");
        sb.append(String.format("  Booking ID       : %s%n", booking.getBookingId()));
        sb.append(String.format("  Customer Name    : %s%n", booking.getCustomerName()));
        sb.append(String.format("  Movie Title      : %s%n", booking.getMovieTitle()));
        sb.append(String.format("  Screening Date   : %s%n", booking.getFormattedDate()));
        sb.append(String.format("  Screening Time   : %s%n", booking.getFormattedTime()));
        sb.append(String.format("  Screen Number    : Screen %d%n", booking.getScreenNumber()));
        sb.append(String.format("  Reserved Seats   : %s%n", booking.getSeatsCommaSeparated()));
        sb.append(String.format("  Number of Seats  : %d%n", booking.getSeatNumbers().size()));
        sb.append(String.format("  Price Per Ticket : Rs. %.2f%n", booking.getTicketPrice()));
        sb.append(String.format("  Total Paid       : Rs. %.2f [SIMULATED PAYMENT]%n", booking.getTotalAmount()));
        sb.append(String.format("  Booking Status   : %s%n", booking.getStatus()));
        sb.append("========================================================\n");
        sb.append("  Please present this Booking ID at the cinema counter. \n");
        sb.append("========================================================\n");
        return sb.toString();
    }
}
