package model;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Booking entity representing a customer's movie ticket reservation.
 * 
 * Demonstrates:
 * - Encapsulation with defensive copying of collections.
 * - Constructor Overloading.
 * - Displayable interface implementation.
 * - Attribute validation (positive amounts, valid status).
 */
public class Booking implements Displayable {
    private String bookingId; // e.g. "B1001"
    private int userId;
    private String customerName;
    private int showId;
    private String movieTitle;
    private LocalDate showDate;
    private LocalTime showTime;
    private int screenNumber;
    private List<String> seatNumbers; // List of reserved seats (e.g. ["A1", "A2"])
    private double ticketPrice;
    private double totalAmount;
    private Timestamp bookingDate;
    private String status; // "CONFIRMED" or "CANCELLED"
    private Timestamp cancellationDate;
    private double refundAmount;

    public static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd-MMM-yyyy");
    public static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("hh:mm a");
    public static final DateTimeFormatter DATETIME_FORMATTER = DateTimeFormatter.ofPattern("dd-MMM-yyyy hh:mm a");

    // Default constructor
    public Booking() {
        this("B0000", 0, 0, 0.0, new Timestamp(System.currentTimeMillis()), "CONFIRMED");
    }

    // Core constructor
    public Booking(String bookingId, int userId, int showId, double totalAmount, Timestamp bookingDate, String status) {
        setBookingId(bookingId);
        this.userId = userId;
        this.showId = showId;
        setTotalAmount(totalAmount);
        this.bookingDate = (bookingDate != null) ? bookingDate : new Timestamp(System.currentTimeMillis());
        setStatus(status);
        this.seatNumbers = new ArrayList<>();
    }

    // Comprehensive constructor
    public Booking(String bookingId, int userId, String customerName, int showId, String movieTitle,
                   LocalDate showDate, LocalTime showTime, int screenNumber, List<String> seatNumbers,
                   double ticketPrice, double totalAmount, Timestamp bookingDate, String status) {
        setBookingId(bookingId);
        this.userId = userId;
        this.customerName = customerName;
        this.showId = showId;
        this.movieTitle = movieTitle;
        this.showDate = showDate;
        this.showTime = showTime;
        this.screenNumber = screenNumber;
        setSeatNumbers(seatNumbers);
        this.ticketPrice = ticketPrice;
        setTotalAmount(totalAmount);
        this.bookingDate = (bookingDate != null) ? bookingDate : new Timestamp(System.currentTimeMillis());
        setStatus(status);
        this.cancellationDate = null;
        this.refundAmount = 0.0;
    }

    // Comprehensive constructor with cancellation metadata (Phase 6)
    public Booking(String bookingId, int userId, String customerName, int showId, String movieTitle,
                   LocalDate showDate, LocalTime showTime, int screenNumber, List<String> seatNumbers,
                   double ticketPrice, double totalAmount, Timestamp bookingDate, String status,
                   Timestamp cancellationDate, double refundAmount) {
        this(bookingId, userId, customerName, showId, movieTitle, showDate, showTime, screenNumber,
                seatNumbers, ticketPrice, totalAmount, bookingDate, status);
        this.cancellationDate = cancellationDate;
        setRefundAmount(refundAmount);
    }

    @Override
    public String getDisplayDetails() {
        if ("CANCELLED".equalsIgnoreCase(status)) {
            return String.format("Booking [%s] | Customer: %s | Movie: %s | Seats: %s | Total: Rs. %.2f | Status: CANCELLED | Refund: Rs. %.2f | Cancelled At: %s",
                    bookingId, (customerName != null ? customerName : "User #" + userId),
                    (movieTitle != null ? movieTitle : "Show #" + showId),
                    getSeatsCommaSeparated(), totalAmount, refundAmount, getFormattedCancellationDate());
        }
        return String.format("Booking [%s] | Customer: %s | Movie: %s | Seats: %s | Total: Rs. %.2f | Status: %s",
                bookingId, (customerName != null ? customerName : "User #" + userId),
                (movieTitle != null ? movieTitle : "Show #" + showId),
                getSeatsCommaSeparated(), totalAmount, status);
    }

    // Seat collection manipulation
    public void addSeatNumber(String seat) {
        if (seat != null && !seat.trim().isEmpty()) {
            this.seatNumbers.add(seat.trim().toUpperCase());
        }
    }

    public String getSeatsCommaSeparated() {
        if (seatNumbers == null || seatNumbers.isEmpty()) {
            return "None";
        }
        return String.join(", ", seatNumbers);
    }

    // Getters and Setters with Validation
    public String getBookingId() {
        return bookingId;
    }

    public void setBookingId(String bookingId) {
        if (bookingId == null || bookingId.trim().isEmpty()) {
            this.bookingId = "B0000";
        } else {
            this.bookingId = bookingId.trim().toUpperCase();
        }
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public int getShowId() {
        return showId;
    }

    public void setShowId(int showId) {
        this.showId = showId;
    }

    public String getMovieTitle() {
        return movieTitle;
    }

    public void setMovieTitle(String movieTitle) {
        this.movieTitle = movieTitle;
    }

    public LocalDate getShowDate() {
        return showDate;
    }

    public void setShowDate(LocalDate showDate) {
        this.showDate = showDate;
    }

    public LocalTime getShowTime() {
        return showTime;
    }

    public void setShowTime(LocalTime showTime) {
        this.showTime = showTime;
    }

    public int getScreenNumber() {
        return screenNumber;
    }

    public void setScreenNumber(int screenNumber) {
        this.screenNumber = screenNumber;
    }

    public List<String> getSeatNumbers() {
        // Return unmodifiable view to ensure defensive encapsulation
        return (seatNumbers != null) ? Collections.unmodifiableList(seatNumbers) : Collections.emptyList();
    }

    public void setSeatNumbers(List<String> seatNumbers) {
        this.seatNumbers = (seatNumbers != null) ? new ArrayList<>(seatNumbers) : new ArrayList<>();
    }

    public double getTicketPrice() {
        return ticketPrice;
    }

    public void setTicketPrice(double ticketPrice) {
        this.ticketPrice = Math.max(0.0, ticketPrice);
    }

    public double getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(double totalAmount) {
        if (totalAmount < 0.0) {
            throw new IllegalArgumentException("Booking total amount cannot be negative.");
        }
        this.totalAmount = totalAmount;
    }

    public Timestamp getBookingDate() {
        return bookingDate;
    }

    public void setBookingDate(Timestamp bookingDate) {
        this.bookingDate = (bookingDate != null) ? bookingDate : new Timestamp(System.currentTimeMillis());
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        if (status == null || (!status.equalsIgnoreCase("CONFIRMED") && !status.equalsIgnoreCase("CANCELLED"))) {
            this.status = "CONFIRMED";
        } else {
            this.status = status.toUpperCase();
        }
    }

    public String getFormattedDate() {
        return (showDate != null) ? showDate.format(DATE_FORMATTER) : "N/A";
    }

    public String getFormattedTime() {
        return (showTime != null) ? showTime.format(TIME_FORMATTER) : "N/A";
    }

    public Timestamp getCancellationDate() {
        return cancellationDate;
    }

    public void setCancellationDate(Timestamp cancellationDate) {
        this.cancellationDate = cancellationDate;
    }

    public double getRefundAmount() {
        return refundAmount;
    }

    public void setRefundAmount(double refundAmount) {
        if (refundAmount < 0.0) {
            throw new IllegalArgumentException("Refund amount cannot be negative.");
        }
        this.refundAmount = refundAmount;
    }

    public String getFormattedCancellationDate() {
        return (cancellationDate != null) ? cancellationDate.toLocalDateTime().format(DATETIME_FORMATTER) : "N/A";
    }

    @Override
    public String toString() {
        if ("CANCELLED".equalsIgnoreCase(status)) {
            return String.format("Booking ID: %-7s | Movie: %-18s | Show: %s %s | Screen: %d | Seats: %-10s | Total: Rs. %-7.2f | Status: %-9s | Refund: Rs. %-6.2f",
                    bookingId, (movieTitle != null ? movieTitle : "Show #" + showId),
                    getFormattedDate(), getFormattedTime(), screenNumber,
                    getSeatsCommaSeparated(), totalAmount, status, refundAmount);
        }
        return String.format("Booking ID: %-7s | Movie: %-18s | Show: %s %s | Screen: %d | Seats: %-10s | Total: Rs. %-7.2f | Status: %s",
                bookingId, (movieTitle != null ? movieTitle : "Show #" + showId),
                getFormattedDate(), getFormattedTime(), screenNumber,
                getSeatsCommaSeparated(), totalAmount, status);
    }
}
