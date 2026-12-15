package database;

import model.Movie;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * MovieDAO handles all database CRUD operations for the 'movies' table.
 * 
 * Demonstrates:
 * - DAO (Data Access Object) architectural design pattern.
 * - Parameterized queries using PreparedStatement to prevent SQL Injection.
 * - try-with-resources for automatic Connection, PreparedStatement, and ResultSet closure.
 * - Retrieving database-generated primary keys via Statement.RETURN_GENERATED_KEYS.
 * - Mapping SQL ResultSet rows to Java Movie domain objects.
 */
public class MovieDAO {

    /**
     * Inserts a new Movie record into the database.
     * Sets the auto-generated primary key on the passed Movie entity.
     * 
     * @param movie Movie object to be saved
     * @return true if insertion was successful, false otherwise
     * @throws SQLException if a database error occurs
     */
    public boolean addMovie(Movie movie) throws SQLException {
        if (movie == null) {
            throw new IllegalArgumentException("Cannot save a null movie.");
        }

        String sql = "INSERT INTO movies (title, genre, duration, language, rating, ticket_price) " +
                     "VALUES (?, ?, ?, ?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, movie.getTitle());
            ps.setString(2, movie.getGenre());
            ps.setInt(3, movie.getDuration());
            ps.setString(4, movie.getLanguage());
            ps.setDouble(5, movie.getRating());
            ps.setDouble(6, movie.getTicketPrice());

            int affectedRows = ps.executeUpdate();
            if (affectedRows > 0) {
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) {
                        movie.setMovieId(rs.getInt(1));
                    }
                }
                return true;
            }
            return false;
        }
    }

    /**
     * Retrieves a single Movie record by its unique primary key ID.
     * 
     * @param movieId Unique movie identifier
     * @return Movie object if found, or null if no record exists
     * @throws SQLException if a database error occurs
     */
    public Movie getMovieById(int movieId) throws SQLException {
        if (movieId <= 0) return null;
        String sql = "SELECT movie_id, title, genre, duration, language, rating, ticket_price " +
                     "FROM movies WHERE movie_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, movieId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return extractMovieFromResultSet(rs);
                }
            }
        }
        return null;
    }

    /**
     * Retrieves all Movie records from the database, ordered by movie_id.
     * 
     * @return List of all Movie objects
     * @throws SQLException if a database error occurs
     */
    public List<Movie> getAllMovies() throws SQLException {
        List<Movie> movies = new ArrayList<>();
        String sql = "SELECT movie_id, title, genre, duration, language, rating, ticket_price " +
                     "FROM movies ORDER BY movie_id ASC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                movies.add(extractMovieFromResultSet(rs));
            }
        }
        return movies;
    }

    /**
     * Updates an existing Movie record in the database.
     * 
     * @param movie Movie entity containing updated attributes and valid movieId
     * @return true if the record was updated, false if not found
     * @throws SQLException if a database error occurs
     */
    public boolean updateMovie(Movie movie) throws SQLException {
        if (movie == null || movie.getMovieId() <= 0) {
            throw new IllegalArgumentException("Cannot update a movie with an invalid ID.");
        }

        String sql = "UPDATE movies SET title = ?, genre = ?, duration = ?, language = ?, " +
                     "rating = ?, ticket_price = ? WHERE movie_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, movie.getTitle());
            ps.setString(2, movie.getGenre());
            ps.setInt(3, movie.getDuration());
            ps.setString(4, movie.getLanguage());
            ps.setDouble(5, movie.getRating());
            ps.setDouble(6, movie.getTicketPrice());
            ps.setInt(7, movie.getMovieId());

            return ps.executeUpdate() > 0;
        }
    }

    /**
     * Searches for movies whose title contains the query string (case-insensitive).
     * 
     * @param query Search keyword
     * @return List of matching Movie objects
     * @throws SQLException if a database error occurs
     */
    public List<Movie> searchMoviesByTitle(String query) throws SQLException {
        List<Movie> movies = new ArrayList<>();
        if (query == null || query.trim().isEmpty()) {
            return getAllMovies();
        }

        String sql = "SELECT movie_id, title, genre, duration, language, rating, ticket_price " +
                     "FROM movies WHERE LOWER(title) LIKE LOWER(?) ORDER BY title ASC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, "%" + query.trim() + "%");

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    movies.add(extractMovieFromResultSet(rs));
                }
            }
        }
        return movies;
    }

    /**
     * Filters movies by genre keyword (case-insensitive).
     * 
     * @param genre Genre search term
     * @return List of matching Movie objects
     * @throws SQLException if a database error occurs
     */
    public List<Movie> getMoviesByGenre(String genre) throws SQLException {
        List<Movie> movies = new ArrayList<>();
        if (genre == null || genre.trim().isEmpty()) {
            return getAllMovies();
        }

        String sql = "SELECT movie_id, title, genre, duration, language, rating, ticket_price " +
                     "FROM movies WHERE LOWER(genre) LIKE LOWER(?) ORDER BY title ASC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, "%" + genre.trim() + "%");

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    movies.add(extractMovieFromResultSet(rs));
                }
            }
        }
        return movies;
    }

    /**
     * Checks if any customer bookings exist for any shows scheduled for this movie.
     * Used for relational safety checks before deleting a movie.
     * 
     * @param movieId Unique movie identifier
     * @return true if bookings exist, false otherwise
     * @throws SQLException if a database error occurs
     */
    public boolean hasBookingsForMovie(int movieId) throws SQLException {
        if (movieId <= 0) return false;
        String sql = "SELECT COUNT(*) FROM bookings b JOIN shows s ON b.show_id = s.show_id WHERE s.movie_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, movieId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1) > 0;
                }
            }
        }
        return false;
    }

    /**
     * Gets the number of shows currently scheduled for a movie.
     * 
     * @param movieId Unique movie identifier
     * @return Count of scheduled shows
     * @throws SQLException if a database error occurs
     */
    public int getShowCountForMovie(int movieId) throws SQLException {
        if (movieId <= 0) return 0;
        String sql = "SELECT COUNT(*) FROM shows WHERE movie_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, movieId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        }
        return 0;
    }

    /**
     * Deletes a Movie record from the database by primary key.
     * Cascading foreign keys in MySQL will automatically remove dependent shows.
     * 
     * @param movieId Unique movie identifier
     * @return true if deleted, false if no record existed
     * @throws SQLException if a database error occurs
     */
    public boolean deleteMovie(int movieId) throws SQLException {
        if (movieId <= 0) return false;
        String sql = "DELETE FROM movies WHERE movie_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, movieId);
            return ps.executeUpdate() > 0;
        }
    }

    /**
     * Helper method to map current ResultSet row to a Movie domain model instance.
     */
    private Movie extractMovieFromResultSet(ResultSet rs) throws SQLException {
        return new Movie(
                rs.getInt("movie_id"),
                rs.getString("title"),
                rs.getString("genre"),
                rs.getInt("duration"),
                rs.getString("language"),
                rs.getDouble("rating"),
                rs.getDouble("ticket_price")
        );
    }
}
