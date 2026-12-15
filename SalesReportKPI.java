package model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Encapsulates high-level Key Performance Indicators (KPIs) for CineBook sales and refunds.
 */
public class SalesReportKPI {
    private final int totalConfirmedBookings;
    private final int totalCancelledBookings;
    private final double grossRevenue;
    private final double totalRefunds;
    private final double netRevenue;

    public SalesReportKPI(int totalConfirmedBookings, int totalCancelledBookings,
                          double grossRevenue, double totalRefunds) {
        this.totalConfirmedBookings = Math.max(0, totalConfirmedBookings);
        this.totalCancelledBookings = Math.max(0, totalCancelledBookings);
        this.grossRevenue = Math.max(0.0, grossRevenue);
        this.totalRefunds = Math.max(0.0, totalRefunds);

        BigDecimal gross = BigDecimal.valueOf(this.grossRevenue);
        BigDecimal refunds = BigDecimal.valueOf(this.totalRefunds);
        this.netRevenue = gross.subtract(refunds).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    public int getTotalConfirmedBookings() {
        return totalConfirmedBookings;
    }

    public int getTotalCancelledBookings() {
        return totalCancelledBookings;
    }

    public int getTotalBookings() {
        return totalConfirmedBookings + totalCancelledBookings;
    }

    public double getGrossRevenue() {
        return grossRevenue;
    }

    public double getTotalRefunds() {
        return totalRefunds;
    }

    public double getNetRevenue() {
        return netRevenue;
    }

    @Override
    public String toString() {
        return String.format("KPIs [Confirmed: %d, Cancelled: %d, Gross: Rs. %.2f, Refunds: Rs. %.2f, Net: Rs. %.2f]",
                totalConfirmedBookings, totalCancelledBookings, grossRevenue, totalRefunds, netRevenue);
    }
}
