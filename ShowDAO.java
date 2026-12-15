package database;

import model.Show;

import java.sql.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * ShowDAO handles all database operations for the 'shows' table.
 * 
 * Demonstrates:
 * - Foreign key referencing between shows and movies.
 * - SQL JOIN operations to populate consolidated presentation fields (movie title).
 * - Safe conversion between java.time.LocalDate / LocalTime and java.sql.Date / Time.
 * - Parameterized PreparedStatement usage and try-with-resources.
 */
public class ShowDAO {

    /**
     * Inserts a new Show screening session into the database.
     * Sets the auto-generated show_id on the passed Show object.
     * 
     * @param show Show object to insert
     * @return true if inserted successfully, false otherwise
     * @throws SQLException if a database error occurs (e.g. invalid movie_id foreign key)
     */
    public boolean addShow(Show show) throws SQLException {
        if (show == null) {
            throw new IllegalArgumentException("Cannot schedule a null show.");
        }
        if (show.getShowDate() == null || show.getShowTime() == null) {
            throw new IllegalArgumentException("Show date and time cannot be null.");
        }

        String sql = "INSERT INTO shows (movie_id, show_date, show_time, screen_number, total_seats, ticket_price) " +
                     "VALUES (?, ?, ?, ?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setInt(1, show.getMovieId());
            ps.setDate(2, java.sql.Date.valueOf(show.getShowDate()));
            ps.setTime(3, java.sql.Time.valueOf(show.getShowTime()));
            ps.setInt(4, show.getScreenNumber());
            ps.setInt(5, show.getTotalSeats());
            ps.setDouble(6, show.getTicketPrice());

            int affectedRows = ps.executeUpdate();
            if (affectedRows > 0) {
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) {
                        show.setShowId(rs.getInt(1));
                    }
                }
                return true;
            }
            return false;
        }
    }

    /**
     * Retrieves a single Show by its primary key ID, joining with movies to get the title.
     * 
     * @param showId Unique show identifier
     * @return Show object if found, or null if no record exists
     * @throws SQLException if a database error occurs
     */
    public Show getShowById(int showId) throws SQLException {
        if (showId <= 0) return null;
        String sql = "SELECT s.show_id, s.movie_id, m.title AS movie_title, s.show_date, s.show_time, " +
                     "s.screen_number, s.total_seats, s.ticket_price " +
                     "FROM shows s " +
                     "JOIN movies m ON s.movie_id = m.movie_id " +
                     "WHERE s.show_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, showId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return extractShowFromResultSet(rs);
                }
            }
        }
        return null;
    }

    /**
     * Retrieves all shows scheduled for a specific movie.
     * 
     * @param movieId Unique movie identifier
     * @return List of Show objects associated with that movie
     * @throws SQLException if a database error occurs
     */
    public List<Show> getShowsByMovieId(int movieId) throws SQLException {
        List<Show> shows = new ArrayList<>();
        if (movieId <= 0) return shows;
        String sql = "SELECT s.show_id, s.movie_id, m.title AS movie_title, s.show_date, s.show_time, " +
                     "s.screen_number, s.total_seats, s.ticket_price " +
                     "FROM shows s " +
                     "JOIN movies m ON s.movie_id = m.movie_id " +
                     "WHERE s.movie_id = ? " +
                     "ORDER BY s.show_date ASC, s.show_time ASC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, movieId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    shows.add(extractShowFromResultSet(rs));
                }
            }
        }
        return shows;
    }

    /**
     * Retrieves all scheduled shows ordered chronologically.
     * 
     * @return List of all Show objects
     * @throws SQLException if a database error occurs
     */
    public List<Show> getAllShows() throws SQLException {
        List<Show> shows = new ArrayList<>();
        String sql = "SELECT s.show_id, s.movie_id, m.title AS movie_title, s.show_date, s.show_time, " +
                     "s.screen_number, s.total_seats, s.ticket_price " +
                     "FROM shows s " +
                     "JOIN movies m ON s.movie_id = m.movie_id " +
                     "ORDER BY s.show_date ASC, s.show_time ASC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                shows.add(extractShowFromResultSet(rs));
            }
        }
        return shows;
    }

    /**
     * Updates an existing Show record in the database.
     * 
     * @param show Show entity containing updated schedule values
     * @return true if updated, false if not found
     * @throws SQLException if a database error occurs
     */
    public boolean updateShow(Show show) throws SQLException {
        if (show == null || show.getShowId() <= 0) {
            throw new IllegalArgumentException("Cannot update a show with an invalid ID.");
        }
        if (show.getShowDate() == null || show.getShowTime() == null) {
            throw new IllegalArgumentException("Show date and time cannot be null.");
        }

        String sql = "UPDATE shows SET movie_id = ?, show_date = ?, show_time = ?, " +
                     "screen_number = ?, total_seats = ?, ticket_price = ? WHERE show_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, show.getMovieId());
            ps.setDate(2, java.sql.Date.valueOf(show.getShowDate()));
            ps.setTime(3, java.sql.Time.valueOf(show.getShowTime()));
            ps.setInt(4, show.getScreenNumber());
            ps.setInt(5, show.getTotalSeats());
            ps.setDouble(6, show.getTicketPrice());
            ps.setInt(7, show.getShowId());

            return ps.executeUpdate() > 0;
        }
    }

    /**
     * Retrieves all shows scheduled on a specific date across all screens.
     * 
     * @param date Target date
     * @return List of Show objects scheduled on that date
     * @throws SQLException if a database error occurs
     */
    public List<Show> getShowsByDate(LocalDate date) throws SQLException {
        List<Show> shows = new ArrayList<>();
        if (date == null) return shows;

        String sql = "SELECT s.show_id, s.movie_id, m.title AS movie_title, s.show_date, s.show_time, " +
                     "s.screen_number, s.total_seats, s.ticket_price " +
                     "FROM shows s " +
                     "JOIN movies m ON s.movie_id = m.movie_id " +
                     "WHERE s.show_date = ? " +
                     "ORDER BY s.screen_number ASC, s.show_time ASC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setDate(1, java.sql.Date.valueOf(date));

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    shows.add(extractShowFromResultSet(rs));
                }
            }
        }
        return shows;
    }

    /**
     * Retrieves all shows scheduled for a specific screen on a specific date.
     * Used for schedule conflict and overlap verification.
     * 
     * @param screenNumber Screen number
     * @param date Date of screening
     * @return List of Show objects on that screen and date
     * @throws SQLException if a database error occurs
     */
    public List<Show> getShowsByScreenAndDate(int screenNumber, LocalDate date) throws SQLException {
        List<Show> shows = new ArrayList<>();
        if (date == null || screenNumber <= 0) return shows;

        String sql = "SELECT s.show_id, s.movie_id, m.title AS movie_title, s.show_date, s.show_time, " +
                     "s.screen_number, s.total_seats, s.ticket_price " +
                     "FROM shows s " +
                     "JOIN movies m ON s.movie_id = m.movie_id " +
                     "WHERE s.screen_number = ? AND s.show_date = ? " +
                     "ORDER BY s.show_time ASC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, screenNumber);
            ps.setDate(2, java.sql.Date.valueOf(date));

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    shows.add(extractShowFromResultSet(rs));
                }
            }
        }
        return shows;
    }

    /**
     * Checks if any customer bookings exist for a specific show.
     * Prevents deleting shows with confirmed bookings.
     * 
     * @param showId Show identifier
     * @return true if bookings exist, false otherwise
     * @throws SQLException if a database error occurs
     */
    public boolean hasBookingsForShow(int showId) throws SQLException {
        if (showId <= 0) return false;
        String sql = "SELECT COUNT(*) FROM bookings WHERE show_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, showId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1) > 0;
                }
            }
        }
        return false;
    }

    /**
     * Deletes a Show record by ID.
     * 
     * @param showId Unique show identifier
     * @return true if deleted, false if not found
     * @throws SQLException if a database error occurs
     */
    public boolean deleteShow(int showId) throws SQLException {
        if (showId <= 0) return false;
        String sql = "DELETE FROM shows WHERE show_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, showId);
            return ps.executeUpdate() > 0;
        }
    }

    private Show extractShowFromResultSet(ResultSet rs) throws SQLException {
        java.sql.Date sqlDate = rs.getDate("show_date");
        java.sql.Time sqlTime = rs.getTime("show_time");
        LocalDate localDate = (sqlDate != null) ? sqlDate.toLocalDate() : null;
        LocalTime localTime = (sqlTime != null) ? sqlTime.toLocalTime() : null;

        return new Show(
                rs.getInt("show_id"),
                rs.getInt("movie_id"),
                rs.getString("movie_title"),
                localDate,
                localTime,
                rs.getInt("screen_number"),
                rs.getInt("total_seats"),
                rs.getDouble("ticket_price")
        );
    }
}
