package model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Model representing theatre seat occupancy metrics for an individual screening session.
 */
public class ShowOccupancyReport {
    private final int showId;
    private final String movieTitle;
    private final LocalDate showDate;
    private final LocalTime showTime;
    private final int screenNumber;
    private final int totalCapacity;
    private final int reservedSeats;
    private final int availableSeats;
    private final double occupancyPercentage;

    public static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd-MMM-yyyy");
    public static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("hh:mm a");

    public ShowOccupancyReport(int showId, String movieTitle, LocalDate showDate, LocalTime showTime,
                               int screenNumber, int totalCapacity, int reservedSeats) {
        this.showId = showId;
        this.movieTitle = (movieTitle != null) ? movieTitle : "Unknown Movie";
        this.showDate = showDate;
        this.showTime = showTime;
        this.screenNumber = screenNumber;
        this.totalCapacity = Math.max(0, totalCapacity);
        this.reservedSeats = Math.max(0, reservedSeats);
        this.availableSeats = Math.max(0, this.totalCapacity - this.reservedSeats);

        if (this.totalCapacity > 0) {
            BigDecimal res = BigDecimal.valueOf(this.reservedSeats);
            BigDecimal cap = BigDecimal.valueOf(this.totalCapacity);
            this.occupancyPercentage = res.divide(cap, 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100))
                    .setScale(2, RoundingMode.HALF_UP)
                    .doubleValue();
        } else {
            this.occupancyPercentage = 0.0;
        }
    }

    public int getShowId() {
        return showId;
    }

    public String getMovieTitle() {
        return movieTitle;
    }

    public LocalDate getShowDate() {
        return showDate;
    }

    public LocalTime getShowTime() {
        return showTime;
    }

    public int getScreenNumber() {
        return screenNumber;
    }

    public int getTotalCapacity() {
        return totalCapacity;
    }

    public int getReservedSeats() {
        return reservedSeats;
    }

    public int getAvailableSeats() {
        return availableSeats;
    }

    public double getOccupancyPercentage() {
        return occupancyPercentage;
    }

    public String getFormattedDate() {
        return (showDate != null) ? showDate.format(DATE_FORMATTER) : "N/A";
    }

    public String getFormattedTime() {
        return (showTime != null) ? showTime.format(TIME_FORMATTER) : "N/A";
    }

    @Override
    public String toString() {
        return String.format("Show #%d | %s | %s %s | Screen %d | %d/%d seats (%.2f%%)",
                showId, movieTitle, getFormattedDate(), getFormattedTime(), screenNumber,
                reservedSeats, totalCapacity, occupancyPercentage);
    }
}
