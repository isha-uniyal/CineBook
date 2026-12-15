package service;

import database.MovieDAO;
import model.Movie;
import util.MovieComparators;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * MovieService manages business logic and validation for Movie operations.
 * Coordinates between presentation layer and MovieDAO.
 * 
 * Demonstrates:
 * - Service Layer Architecture.
 * - Business Rule Validation (durations, ratings, prices).
 * - Java Collections Framework & Sorting (Comparable natural order vs Comparator strategies).
 * - Exception handling & defensive copying.
 */
public class MovieService {
    private final MovieDAO movieDAO;

    public MovieService() {
        this.movieDAO = new MovieDAO();
    }

    // Constructor with dependency injection (useful for testing)
    public MovieService(MovieDAO movieDAO) {
        this.movieDAO = (movieDAO != null) ? movieDAO : new MovieDAO();
    }

    /**
     * Adds a new movie after validating all business constraints.
     * 
     * @param movie Movie entity to persist
     * @return true if successfully inserted, false otherwise
     */
    public boolean addMovie(Movie movie) {
        if (movie == null) {
            System.err.println("[MovieService ERROR] Cannot add a null movie.");
            return false;
        }

        // Validate business constraints
        if (movie.getTitle() == null || movie.getTitle().trim().isEmpty()) {
            throw new IllegalArgumentException("Movie title cannot be blank.");
        }
        if (movie.getGenre() == null || movie.getGenre().trim().isEmpty()) {
            throw new IllegalArgumentException("Movie genre cannot be blank.");
        }
        if (movie.getDuration() <= 0) {
            throw new IllegalArgumentException("Movie duration must be greater than 0 minutes.");
        }
        if (movie.getLanguage() == null || movie.getLanguage().trim().isEmpty()) {
            throw new IllegalArgumentException("Movie language cannot be blank.");
        }
        if (movie.getRating() < 0.0 || movie.getRating() > 10.0) {
            throw new IllegalArgumentException("Movie rating must be between 0.0 and 10.0.");
        }
        if (movie.getTicketPrice() <= 0.0) {
            throw new IllegalArgumentException("Movie base ticket price must be positive.");
        }

        try {
            return movieDAO.addMovie(movie);
        } catch (SQLException e) {
            System.err.println("[MovieService ERROR] Database failure adding movie: " + e.getMessage());
            return false;
        }
    }

    /**
     * Retrieves all movies from the catalog.
     * 
     * @return List of all movies, or empty list on failure
     */
    public List<Movie> getAllMovies() {
        try {
            return movieDAO.getAllMovies();
        } catch (SQLException e) {
            System.err.println("[MovieService ERROR] Failed to fetch movies: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * Finds a movie by its primary key ID.
     * 
     * @param movieId Movie ID
     * @return Movie object or null if not found
     */
    public Movie getMovieById(int movieId) {
        if (movieId <= 0) return null;
        try {
            return movieDAO.getMovieById(movieId);
        } catch (SQLException e) {
            System.err.println("[MovieService ERROR] Failed to fetch movie #" + movieId + ": " + e.getMessage());
            return null;
        }
    }

    /**
     * Searches movies by title (partial match, case-insensitive).
     * 
     * @param query Search keyword
     * @return List of matching movies
     */
    public List<Movie> searchMoviesByTitle(String query) {
        try {
            return movieDAO.searchMoviesByTitle(query);
        } catch (SQLException e) {
            System.err.println("[MovieService ERROR] Search failed: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * Filters movies by genre keyword (case-insensitive).
     * 
     * @param genre Genre keyword
     * @return List of matching movies
     */
    public List<Movie> getMoviesByGenre(String genre) {
        try {
            return movieDAO.getMoviesByGenre(genre);
        } catch (SQLException e) {
            System.err.println("[MovieService ERROR] Genre filter failed: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * Updates an existing movie record after validating attributes.
     * 
     * @param movie Movie entity containing updated values
     * @return true if updated, false otherwise
     */
    public boolean updateMovie(Movie movie) {
        if (movie == null || movie.getMovieId() <= 0) {
            System.err.println("[MovieService ERROR] Invalid movie or movie ID.");
            return false;
        }

        if (movie.getTitle() == null || movie.getTitle().trim().isEmpty()) {
            throw new IllegalArgumentException("Movie title cannot be blank.");
        }
        if (movie.getDuration() <= 0) {
            throw new IllegalArgumentException("Movie duration must be greater than 0 minutes.");
        }
        if (movie.getRating() < 0.0 || movie.getRating() > 10.0) {
            throw new IllegalArgumentException("Movie rating must be between 0.0 and 10.0.");
        }
        if (movie.getTicketPrice() <= 0.0) {
            throw new IllegalArgumentException("Movie ticket price must be positive.");
        }

        try {
            return movieDAO.updateMovie(movie);
        } catch (SQLException e) {
            System.err.println("[MovieService ERROR] Failed to update movie: " + e.getMessage());
            return false;
        }
    }

    /**
     * Deletes a movie by ID.
     * Checks if active bookings exist to avoid violating booking histories.
     * 
     * @param movieId Movie ID
     * @return true if deleted, false if bookings exist or delete failed
     */
    public boolean deleteMovie(int movieId) {
        if (movieId <= 0) return false;
        try {
            if (movieDAO.hasBookingsForMovie(movieId)) {
                System.err.println("[MovieService WARNING] Cannot delete movie #" + movieId +
                        " because confirmed customer bookings exist for its shows.");
                return false;
            }
            return movieDAO.deleteMovie(movieId);
        } catch (SQLException e) {
            System.err.println("[MovieService ERROR] Failed to delete movie: " + e.getMessage());
            return false;
        }
    }

    /**
     * Checks if confirmed customer bookings exist for a movie.
     */
    public boolean hasBookingsForMovie(int movieId) {
        try {
            return movieDAO.hasBookingsForMovie(movieId);
        } catch (SQLException e) {
            return false;
        }
    }

    // -------------------------------------------------------------------------
    // SORTING OPERATIONS (Demonstrating Comparable vs Comparator)
    // -------------------------------------------------------------------------

    /**
     * Sorts movies alphabetically by title using Comparable<Movie> natural ordering.
     */
    public List<Movie> sortMoviesByTitle(List<Movie> movies) {
        if (movies == null) return new ArrayList<>();
        List<Movie> sorted = new ArrayList<>(movies);
        Collections.sort(sorted); // Relies on Movie.compareTo()
        return sorted;
    }

    /**
     * Sorts movies by rating in descending order (highest first) using MovieComparators.BY_RATING.
     */
    public List<Movie> sortMoviesByRating(List<Movie> movies) {
        if (movies == null) return new ArrayList<>();
        List<Movie> sorted = new ArrayList<>(movies);
        sorted.sort(MovieComparators.BY_RATING);
        return sorted;
    }

    /**
     * Sorts movies by ticket price in ascending order (cheapest first) using MovieComparators.BY_PRICE.
     */
    public List<Movie> sortMoviesByPrice(List<Movie> movies) {
        if (movies == null) return new ArrayList<>();
        List<Movie> sorted = new ArrayList<>(movies);
        sorted.sort(MovieComparators.BY_PRICE);
        return sorted;
    }

    /**
     * Sorts movies by runtime duration in ascending order (shortest first) using MovieComparators.BY_DURATION.
     */
    public List<Movie> sortMoviesByDuration(List<Movie> movies) {
        if (movies == null) return new ArrayList<>();
        List<Movie> sorted = new ArrayList<>(movies);
        sorted.sort(MovieComparators.BY_DURATION);
        return sorted;
    }
}
