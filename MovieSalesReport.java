package model;

/**
 * Model representing aggregated sales and revenue metrics for a single movie.
 */
public class MovieSalesReport {
    private final int movieId;
    private final String title;
    private final int confirmedBookingsCount;
    private final int ticketsSold;
    private final double grossRevenue;

    public MovieSalesReport(int movieId, String title, int confirmedBookingsCount, int ticketsSold, double grossRevenue) {
        this.movieId = movieId;
        this.title = (title != null) ? title : "Unknown Movie";
        this.confirmedBookingsCount = Math.max(0, confirmedBookingsCount);
        this.ticketsSold = Math.max(0, ticketsSold);
        this.grossRevenue = Math.max(0.0, grossRevenue);
    }

    public int getMovieId() {
        return movieId;
    }

    public String getTitle() {
        return title;
    }

    public int getConfirmedBookingsCount() {
        return confirmedBookingsCount;
    }

    public int getTicketsSold() {
        return ticketsSold;
    }

    public double getGrossRevenue() {
        return grossRevenue;
    }

    @Override
    public String toString() {
        return String.format("Movie: %-25s | Confirmed: %3d | Tickets: %3d | Gross: Rs. %8.2f",
                title, confirmedBookingsCount, ticketsSold, grossRevenue);
    }
}
