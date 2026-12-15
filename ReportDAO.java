package database;

import model.DailySalesReport;
import model.MovieSalesReport;
import model.SalesReportKPI;
import model.ShowOccupancyReport;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * ReportDAO provides administrative analytics and aggregated reporting queries.
 * 
 * Demonstrates:
 * - Complex SQL Aggregations (COUNT, SUM, CASE WHEN, COALESCE).
 * - Multi-table SQL joins avoiding Cartesian product multiplication through subqueries.
 * - Parameterized date-range filtering preventing SQL injection.
 * - Safe numeric division and mapping to domain report models.
 */
public class ReportDAO {

    /**
     * Computes high-level sales and revenue Key Performance Indicators (KPIs).
     * 
     * @return SalesReportKPI object containing confirmed/cancelled counts, gross revenue, refunds, and net revenue.
     * @throws SQLException if a database error occurs
     */
    public SalesReportKPI getKPIs() throws SQLException {
        String sql = "SELECT " +
                     "    COUNT(CASE WHEN status = 'CONFIRMED' THEN 1 END) AS confirmed_count, " +
                     "    COUNT(CASE WHEN status = 'CANCELLED' THEN 1 END) AS cancelled_count, " +
                     "    COALESCE(SUM(CASE WHEN status = 'CONFIRMED' THEN total_amount ELSE 0 END), 0.0) AS gross_revenue, " +
                     "    COALESCE(SUM(CASE WHEN status = 'CANCELLED' THEN refund_amount ELSE 0 END), 0.0) AS total_refunds " +
                     "FROM bookings";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            if (rs.next()) {
                int confirmed = rs.getInt("confirmed_count");
                int cancelled = rs.getInt("cancelled_count");
                double gross = rs.getDouble("gross_revenue");
                double refunds = rs.getDouble("total_refunds");
                return new SalesReportKPI(confirmed, cancelled, gross, refunds);
            }
        }
        return new SalesReportKPI(0, 0, 0.0, 0.0);
    }

    /**
     * Aggregates sales metrics for each movie in the catalog.
     * Accurately distinguishes between booking transactions and individual tickets sold
     * without Cartesian duplication.
     * 
     * @return List of MovieSalesReport objects ordered by revenue descending
     * @throws SQLException if a database error occurs
     */
    public List<MovieSalesReport> getMovieWiseReports() throws SQLException {
        List<MovieSalesReport> list = new ArrayList<>();

        String sql = "SELECT m.movie_id, m.title, " +
                     "       COALESCE(b_agg.confirmed_count, 0) AS confirmed_bookings, " +
                     "       COALESCE(s_agg.tickets_sold, 0) AS tickets_sold, " +
                     "       COALESCE(b_agg.gross_revenue, 0.0) AS gross_revenue " +
                     "FROM movies m " +
                     "LEFT JOIN ( " +
                     "    SELECT s.movie_id, " +
                     "           COUNT(b.booking_id) AS confirmed_count, " +
                     "           SUM(b.total_amount) AS gross_revenue " +
                     "    FROM shows s " +
                     "    JOIN bookings b ON s.show_id = b.show_id AND b.status = 'CONFIRMED' " +
                     "    GROUP BY s.movie_id " +
                     ") b_agg ON m.movie_id = b_agg.movie_id " +
                     "LEFT JOIN ( " +
                     "    SELECT s.movie_id, " +
                     "           COUNT(bs.booking_seat_id) AS tickets_sold " +
                     "    FROM shows s " +
                     "    JOIN bookings b ON s.show_id = b.show_id AND b.status = 'CONFIRMED' " +
                     "    JOIN booking_seats bs ON b.booking_id = bs.booking_id " +
                     "    GROUP BY s.movie_id " +
                     ") s_agg ON m.movie_id = s_agg.movie_id " +
                     "ORDER BY gross_revenue DESC, tickets_sold DESC, m.title ASC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                list.add(new MovieSalesReport(
                        rs.getInt("movie_id"),
                        rs.getString("title"),
                        rs.getInt("confirmed_bookings"),
                        rs.getInt("tickets_sold"),
                        rs.getDouble("gross_revenue")
                ));
            }
        }
        return list;
    }

    /**
     * Calculates theatre seat occupancy metrics for every screening session.
     * Only actively reserved seats (in booking_seats) are counted; released seats are excluded.
     * 
     * @return List of ShowOccupancyReport objects ordered by show date and time
     * @throws SQLException if a database error occurs
     */
    public List<ShowOccupancyReport> getShowWiseOccupancyReports() throws SQLException {
        List<ShowOccupancyReport> list = new ArrayList<>();

        String sql = "SELECT s.show_id, m.title AS movie_title, s.show_date, s.show_time, s.screen_number, " +
                     "       s.total_seats, " +
                     "       COUNT(bs.booking_seat_id) AS reserved_seats " +
                     "FROM shows s " +
                     "JOIN movies m ON s.movie_id = m.movie_id " +
                     "LEFT JOIN booking_seats bs ON s.show_id = bs.show_id " +
                     "GROUP BY s.show_id, m.title, s.show_date, s.show_time, s.screen_number, s.total_seats " +
                     "ORDER BY s.show_date ASC, s.show_time ASC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                Date sqlDate = rs.getDate("show_date");
                java.sql.Time sqlTime = rs.getTime("show_time");
                LocalDate localDate = (sqlDate != null) ? sqlDate.toLocalDate() : null;
                LocalTime localTime = (sqlTime != null) ? sqlTime.toLocalTime() : null;

                list.add(new ShowOccupancyReport(
                        rs.getInt("show_id"),
                        rs.getString("movie_title"),
                        localDate,
                        localTime,
                        rs.getInt("screen_number"),
                        rs.getInt("total_seats"),
                        rs.getInt("reserved_seats")
                ));
            }
        }
        return list;
    }

    /**
     * Computes daily booking counts, cancellations, gross revenue, refunds, and net revenue
     * for a given date range.
     * 
     * @param startDate Range start date (inclusive)
     * @param endDate Range end date (inclusive)
     * @return List of DailySalesReport records ordered chronologically
     * @throws SQLException if a database error occurs
     */
    public List<DailySalesReport> getDateWiseSalesReports(LocalDate startDate, LocalDate endDate) throws SQLException {
        List<DailySalesReport> list = new ArrayList<>();
        if (startDate == null || endDate == null) {
            return list;
        }

        String sql = "SELECT DATE(booking_date) AS report_date, " +
                     "       COUNT(CASE WHEN status = 'CONFIRMED' THEN 1 END) AS confirmed_count, " +
                     "       COUNT(CASE WHEN status = 'CANCELLED' THEN 1 END) AS cancelled_count, " +
                     "       COALESCE(SUM(CASE WHEN status = 'CONFIRMED' THEN total_amount ELSE 0 END), 0.0) AS gross_revenue, " +
                     "       COALESCE(SUM(CASE WHEN status = 'CANCELLED' THEN refund_amount ELSE 0 END), 0.0) AS refund_amount " +
                     "FROM bookings " +
                     "WHERE DATE(booking_date) BETWEEN ? AND ? " +
                     "GROUP BY DATE(booking_date) " +
                     "ORDER BY report_date ASC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Date sqlDate = rs.getDate("report_date");
                    LocalDate reportDate = (sqlDate != null) ? sqlDate.toLocalDate() : null;

                    list.add(new DailySalesReport(
                            reportDate,
                            rs.getInt("confirmed_count"),
                            rs.getInt("cancelled_count"),
                            rs.getDouble("gross_revenue"),
                            rs.getDouble("refund_amount")
                    ));
                }
            }
        }
        return list;
    }
}
