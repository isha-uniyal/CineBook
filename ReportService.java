package service;

import database.ReportDAO;
import model.DailySalesReport;
import model.MovieSalesReport;
import model.SalesReportKPI;
import model.ShowOccupancyReport;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * ReportService coordinates administrative analytics workflows and provides
 * clean business abstraction over ReportDAO.
 */
public class ReportService {
    private final ReportDAO reportDAO;

    public ReportService() {
        this.reportDAO = new ReportDAO();
    }

    public ReportService(ReportDAO reportDAO) {
        this.reportDAO = (reportDAO != null) ? reportDAO : new ReportDAO();
    }

    /**
     * Retrieves overarching sales and refund Key Performance Indicators.
     */
    public SalesReportKPI getKPIs() {
        try {
            return reportDAO.getKPIs();
        } catch (SQLException e) {
            System.err.println("[ReportService ERROR] Failed to fetch KPIs: " + e.getMessage());
            return new SalesReportKPI(0, 0, 0.0, 0.0);
        }
    }

    /**
     * Retrieves sales and ticket volume metrics broken down by movie.
     */
    public List<MovieSalesReport> getMovieWiseSalesReport() {
        try {
            return reportDAO.getMovieWiseReports();
        } catch (SQLException e) {
            System.err.println("[ReportService ERROR] Failed to fetch movie sales report: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * Retrieves seat occupancy and capacity utilization across all scheduled shows.
     */
    public List<ShowOccupancyReport> getShowWiseOccupancyReport() {
        try {
            return reportDAO.getShowWiseOccupancyReports();
        } catch (SQLException e) {
            System.err.println("[ReportService ERROR] Failed to fetch show occupancy report: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * Retrieves daily revenue, cancellation, and refund metrics for a given date range.
     * 
     * @param startDate Range start date (inclusive)
     * @param endDate Range end date (inclusive)
     * @return List of daily records
     */
    public List<DailySalesReport> getDateWiseSalesReport(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Start date and end date must not be null.");
        }
        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("Start date cannot be after end date.");
        }

        try {
            return reportDAO.getDateWiseSalesReports(startDate, endDate);
        } catch (SQLException e) {
            System.err.println("[ReportService ERROR] Failed to fetch date-wise sales report: " + e.getMessage());
            return new ArrayList<>();
        }
    }
}
