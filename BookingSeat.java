package model;

/**
 * BookingSeat represents an individual seat reserved under a booking.
 * 
 * Demonstrates:
 * - Entity composition and foreign key modeling in OOP.
 * - Encapsulation and attribute validation.
 */
public class BookingSeat {
    private int bookingSeatId;
    private String bookingId;
    private int showId;
    private String seatNumber;

    // Default constructor
    public BookingSeat() {
        this(0, "B0000", 0, "A1");
    }

    // Constructor without bookingSeatId
    public BookingSeat(String bookingId, int showId, String seatNumber) {
        this(0, bookingId, showId, seatNumber);
    }

    // Fully parameterized constructor
    public BookingSeat(int bookingSeatId, String bookingId, int showId, String seatNumber) {
        this.bookingSeatId = bookingSeatId;
        this.bookingId = (bookingId != null) ? bookingId.trim().toUpperCase() : "B0000";
        this.showId = showId;
        setSeatNumber(seatNumber);
    }

    // Getters and Setters with Validation
    public int getBookingSeatId() {
        return bookingSeatId;
    }

    public void setBookingSeatId(int bookingSeatId) {
        this.bookingSeatId = bookingSeatId;
    }

    public String getBookingId() {
        return bookingId;
    }

    public void setBookingId(String bookingId) {
        this.bookingId = (bookingId != null) ? bookingId.trim().toUpperCase() : "B0000";
    }

    public int getShowId() {
        return showId;
    }

    public void setShowId(int showId) {
        this.showId = showId;
    }

    public String getSeatNumber() {
        return seatNumber;
    }

    public void setSeatNumber(String seatNumber) {
        if (seatNumber == null || seatNumber.trim().isEmpty()) {
            throw new IllegalArgumentException("Seat number cannot be null or empty.");
        }
        this.seatNumber = seatNumber.trim().toUpperCase();
    }

    @Override
    public String toString() {
        return String.format("BookingSeat [ID: %d | Booking: %s | Show: %d | Seat: %s]",
                bookingSeatId, bookingId, showId, seatNumber);
    }
}
