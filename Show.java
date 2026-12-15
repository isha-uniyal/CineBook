package model;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Show represents a movie screening session at a specific screen, date, and time.
 * 
 * Demonstrates:
 * - Java 8 Date-Time API (LocalDate, LocalTime).
 * - Encapsulation with parameter validation.
 * - Constructor Overloading and this keyword.
 * - Displayable interface implementation.
 */
public class Show implements Displayable {
    private int showId;
    private int movieId;
    private String movieTitle; // populated for convenience in display
    private LocalDate showDate;
    private LocalTime showTime;
    private int screenNumber;
    private int totalSeats;
    private double ticketPrice;

    public static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd-MMM-yyyy");
    public static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("hh:mm a");

    // Default constructor
    public Show() {
        this(0, 0, "Untitled Movie", LocalDate.now(), LocalTime.of(18, 0), 1, 20, 200.0);
    }

    // Basic constructor without title and price
    public Show(int showId, int movieId, LocalDate showDate, LocalTime showTime, int screenNumber, int totalSeats) {
        this(showId, movieId, "Movie #" + movieId, showDate, showTime, screenNumber, totalSeats, 0.0);
    }

    // Fully parameterized constructor
    public Show(int showId, int movieId, String movieTitle, LocalDate showDate, LocalTime showTime,
                int screenNumber, int totalSeats, double ticketPrice) {
        this.showId = showId;
        this.movieId = movieId;
        this.movieTitle = (movieTitle != null && !movieTitle.trim().isEmpty()) ? movieTitle.trim() : "Movie #" + movieId;
        setShowDate(showDate);
        setShowTime(showTime);
        setScreenNumber(screenNumber);
        setTotalSeats(totalSeats);
        this.ticketPrice = Math.max(0.0, ticketPrice);
    }

    @Override
    public String getDisplayDetails() {
        return String.format("Show #%d: '%s' | Date: %s | Time: %s | Screen: %d | Total Seats: %d | Price: Rs. %.2f",
                showId, movieTitle, getFormattedDate(), getFormattedTime(), screenNumber, totalSeats, ticketPrice);
    }

    // Getters and Setters with Validation
    public int getShowId() {
        return showId;
    }

    public void setShowId(int showId) {
        this.showId = showId;
    }

    public int getMovieId() {
        return movieId;
    }

    public void setMovieId(int movieId) {
        this.movieId = movieId;
    }

    public String getMovieTitle() {
        return movieTitle;
    }

    public void setMovieTitle(String movieTitle) {
        this.movieTitle = (movieTitle != null && !movieTitle.trim().isEmpty()) ? movieTitle.trim() : "Movie #" + movieId;
    }

    public LocalDate getShowDate() {
        return showDate;
    }

    public void setShowDate(LocalDate showDate) {
        if (showDate == null) {
            throw new IllegalArgumentException("Show date cannot be null.");
        }
        this.showDate = showDate;
    }

    public LocalTime getShowTime() {
        return showTime;
    }

    public void setShowTime(LocalTime showTime) {
        if (showTime == null) {
            throw new IllegalArgumentException("Show time cannot be null.");
        }
        this.showTime = showTime;
    }

    public int getScreenNumber() {
        return screenNumber;
    }

    public void setScreenNumber(int screenNumber) {
        if (screenNumber <= 0) {
            throw new IllegalArgumentException("Screen number must be a positive integer (> 0).");
        }
        this.screenNumber = screenNumber;
    }

    public int getTotalSeats() {
        return totalSeats;
    }

    public void setTotalSeats(int totalSeats) {
        if (totalSeats <= 0) {
            throw new IllegalArgumentException("Total seats must be a positive integer (> 0).");
        }
        this.totalSeats = totalSeats;
    }

    public double getTicketPrice() {
        return ticketPrice;
    }

    public void setTicketPrice(double ticketPrice) {
        this.ticketPrice = Math.max(0.0, ticketPrice);
    }

    public String getFormattedDate() {
        return (showDate != null) ? showDate.format(DATE_FORMATTER) : "N/A";
    }

    public String getFormattedTime() {
        return (showTime != null) ? showTime.format(TIME_FORMATTER) : "N/A";
    }

    @Override
    public String toString() {
        return String.format("Show ID: %-3d | Movie: %-20s | Date: %-11s | Time: %-8s | Screen: %d | Seats: %d | Price: Rs. %-6.2f",
                showId, movieTitle, getFormattedDate(), getFormattedTime(), screenNumber, totalSeats, ticketPrice);
    }
}
