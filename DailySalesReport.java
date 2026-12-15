package model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Model representing aggregated financial and booking metrics for a specific calendar date.
 */
public class DailySalesReport {
    private final LocalDate reportDate;
    private final int confirmedBookingsCount;
    private final int cancelledBookingsCount;
    private final double grossRevenue;
    private final double refundAmount;
    private final double netRevenue;

    public static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd-MMM-yyyy");

    public DailySalesReport(LocalDate reportDate, int confirmedBookingsCount, int cancelledBookingsCount,
                            double grossRevenue, double refundAmount) {
        this.reportDate = reportDate;
        this.confirmedBookingsCount = Math.max(0, confirmedBookingsCount);
        this.cancelledBookingsCount = Math.max(0, cancelledBookingsCount);
        this.grossRevenue = Math.max(0.0, grossRevenue);
        this.refundAmount = Math.max(0.0, refundAmount);

        BigDecimal gross = BigDecimal.valueOf(this.grossRevenue);
        BigDecimal ref = BigDecimal.valueOf(this.refundAmount);
        this.netRevenue = gross.subtract(ref).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    public LocalDate getReportDate() {
        return reportDate;
    }

    public int getConfirmedBookingsCount() {
        return confirmedBookingsCount;
    }

    public int getCancelledBookingsCount() {
        return cancelledBookingsCount;
    }

    public int getTotalBookings() {
        return confirmedBookingsCount + cancelledBookingsCount;
    }

    public double getGrossRevenue() {
        return grossRevenue;
    }

    public double getRefundAmount() {
        return refundAmount;
    }

    public double getNetRevenue() {
        return netRevenue;
    }

    public String getFormattedDate() {
        return (reportDate != null) ? reportDate.format(DATE_FORMATTER) : "N/A";
    }

    @Override
    public String toString() {
        return String.format("Date: %s | Confirmed: %2d | Cancelled: %2d | Gross: Rs. %8.2f | Refunds: Rs. %8.2f | Net: Rs. %8.2f",
                getFormattedDate(), confirmedBookingsCount, cancelledBookingsCount, grossRevenue, refundAmount, netRevenue);
    }
}
