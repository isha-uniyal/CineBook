package util;

import model.Movie;

import java.util.Comparator;

/**
 * MovieComparators provides reusable, external sorting strategies for Movie entities.
 * 
 * Demonstrates:
 * - Difference between Comparable (entity natural order) and Comparator (external sorting policies).
 * - Java Collections Framework sorting.
 * - Lambda expressions: (m1, m2) -> Double.compare(...)
 * - Static utility members.
 */
public class MovieComparators {

    // Private constructor to prevent direct instantiation
    private MovieComparators() {
    }

    /**
     * Sorts movies by rating in descending order (highest rated first).
     */
    public static final Comparator<Movie> BY_RATING = (m1, m2) -> {
        if (m1 == null && m2 == null) return 0;
        if (m1 == null) return 1;
        if (m2 == null) return -1;
        return Double.compare(m2.getRating(), m1.getRating());
    };

    /**
     * Sorts movies by ticket price in ascending order (cheapest first).
     */
    public static final Comparator<Movie> BY_PRICE = (m1, m2) -> {
        if (m1 == null && m2 == null) return 0;
        if (m1 == null) return 1;
        if (m2 == null) return -1;
        return Double.compare(m1.getTicketPrice(), m2.getTicketPrice());
    };

    /**
     * Sorts movies alphabetically by title (case-insensitive).
     */
    public static final Comparator<Movie> BY_TITLE = (m1, m2) -> {
        if (m1 == null && m2 == null) return 0;
        if (m1 == null) return 1;
        if (m2 == null) return -1;
        return m1.getTitle().compareToIgnoreCase(m2.getTitle());
    };

    /**
     * Sorts movies by runtime duration in ascending order (shortest first).
     */
    public static final Comparator<Movie> BY_DURATION = (m1, m2) -> {
        if (m1 == null && m2 == null) return 0;
        if (m1 == null) return 1;
        if (m2 == null) return -1;
        return Integer.compare(m1.getDuration(), m2.getDuration());
    };
}
