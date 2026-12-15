package model;

import java.util.Objects;

/**
 * Movie entity class representing a film in CineBook.
 * 
 * Demonstrates:
 * - Encapsulation (private fields, validated getters/setters).
 * - Constructor Overloading and this keyword chaining.
 * - Comparable interface (natural alphabetical sorting by title).
 * - Displayable interface.
 * - equals() and hashCode() override based on movieId.
 */
public class Movie implements Comparable<Movie>, Displayable {
    private int movieId;
    private String title;
    private String genre;
    private int duration; // in minutes (> 0)
    private String language;
    private double rating; // between 0.0 and 10.0
    private double ticketPrice; // in INR (> 0)

    // Default constructor
    public Movie() {
        this(0, "Untitled Movie", "General", 120, "English", 7.0, 150.0);
    }

    // Constructor without movieId (for new movie entries before database assigns auto-increment ID)
    public Movie(String title, String genre, int duration, String language, double rating, double ticketPrice) {
        this(0, title, genre, duration, language, rating, ticketPrice);
    }

    // Fully parameterized constructor
    public Movie(int movieId, String title, String genre, int duration, String language, double rating, double ticketPrice) {
        this.movieId = movieId;
        setTitle(title);
        setGenre(genre);
        setDuration(duration);
        setLanguage(language);
        setRating(rating);
        setTicketPrice(ticketPrice);
    }

    // Natural sorting implementation by Movie Title (case-insensitive)
    @Override
    public int compareTo(Movie other) {
        if (other == null || other.title == null) {
            return 1;
        }
        return this.title.compareToIgnoreCase(other.title);
    }

    // Interface method implementation
    @Override
    public String getDisplayDetails() {
        return String.format("Movie #%d: '%s' | Genre: %s | %d mins | Lang: %s | Rating: %.1f/10 | Rs. %.2f",
                movieId, title, genre, duration, language, rating, ticketPrice);
    }

    // Getters and Setters with Validation
    public int getMovieId() {
        return movieId;
    }

    public void setMovieId(int movieId) {
        this.movieId = movieId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("Movie title cannot be null or empty.");
        }
        this.title = title.trim();
    }

    public String getGenre() {
        return genre;
    }

    public void setGenre(String genre) {
        this.genre = (genre != null && !genre.trim().isEmpty()) ? genre.trim() : "General";
    }

    public int getDuration() {
        return duration;
    }

    public void setDuration(int duration) {
        if (duration <= 0) {
            throw new IllegalArgumentException("Movie duration must be a positive integer (> 0 minutes).");
        }
        this.duration = duration;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = (language != null && !language.trim().isEmpty()) ? language.trim() : "English";
    }

    public double getRating() {
        return rating;
    }

    public void setRating(double rating) {
        if (rating < 0.0 || rating > 10.0) {
            throw new IllegalArgumentException("Movie rating must be between 0.0 and 10.0 (received: " + rating + ").");
        }
        this.rating = rating;
    }

    public double getTicketPrice() {
        return ticketPrice;
    }

    public void setTicketPrice(double ticketPrice) {
        if (ticketPrice <= 0.0) {
            throw new IllegalArgumentException("Ticket price must be positive (> Rs. 0.0).");
        }
        this.ticketPrice = ticketPrice;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Movie movie = (Movie) o;
        return movieId == movie.movieId;
    }

    @Override
    public int hashCode() {
        return Objects.hash(movieId);
    }

    @Override
    public String toString() {
        return String.format("ID: %-3d | %-20s | %-12s | %3d mins | %-8s | Rating: %4.1f/10 | Rs. %-6.2f",
                movieId, title, genre, duration, language, rating, ticketPrice);
    }
}
