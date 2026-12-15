package service;

import database.MovieDAO;
import database.ShowDAO;
import model.Movie;
import model.Show;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * ShowService manages business logic, scheduling validation, and schedule overlap
 * detection for theatre screening sessions.
 * 
 * Demonstrates:
 * - Service Layer Architecture.
 * - Complex Business Constraint Enforcement (screen conflicts, past date prevention).
 * - Java 8 Date-Time API (LocalDate, LocalTime, LocalDateTime).
 * - Relational integrity checking across Show and Movie entities.
 */
public class ShowService {
    private final ShowDAO showDAO;
    private final MovieDAO movieDAO;

    public ShowService() {
        this.showDAO = new ShowDAO();
        this.movieDAO = new MovieDAO();
    }

    public ShowService(ShowDAO showDAO, MovieDAO movieDAO) {
        this.showDAO = (showDAO != null) ? showDAO : new ShowDAO();
        this.movieDAO = (movieDAO != null) ? movieDAO : new MovieDAO();
    }

    /**
     * Schedules a new show after verifying:
     * 1. The associated movie exists in the database.
     * 2. The date and time are not in the past.
     * 3. Valid screen number and seat capacity.
     * 4. No schedule overlap exists on the requested screen considering movie duration.
     * 
     * @param show Show entity to schedule
     * @return true if successfully created, false otherwise
     */
    public boolean addShow(Show show) {
        if (show == null) {
            System.err.println("[ShowService ERROR] Cannot schedule a null show.");
            return false;
        }

        // 1. Verify movie exists
        if (show.getMovieId() <= 0) {
            throw new IllegalArgumentException("Invalid movie ID: " + show.getMovieId());
        }

        Movie movie;
        try {
            movie = movieDAO.getMovieById(show.getMovieId());
        } catch (SQLException e) {
            System.err.println("[ShowService ERROR] Error checking movie existence: " + e.getMessage());
            return false;
        }

        if (movie == null) {
            throw new IllegalArgumentException("Cannot schedule show: Movie with ID #" + show.getMovieId() + " does not exist.");
        }

        // Populate movie title if not already populated
        show.setMovieTitle(movie.getTitle());

        // 2. Validate Date and Time (Must not be in the past)
        if (show.getShowDate() == null || show.getShowTime() == null) {
            throw new IllegalArgumentException("Show date and time must be specified.");
        }

        LocalDateTime showDateTime = LocalDateTime.of(show.getShowDate(), show.getShowTime());
        if (showDateTime.isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Cannot schedule a show in the past (" +
                    show.getShowDate() + " " + show.getShowTime() + ").");
        }

        // 3. Screen and capacity validation
        if (show.getScreenNumber() <= 0) {
            throw new IllegalArgumentException("Screen number must be a positive integer.");
        }
        if (show.getTotalSeats() <= 0) {
            throw new IllegalArgumentException("Total seats must be greater than 0.");
        }

        // Default ticket price from Movie if not specified
        if (show.getTicketPrice() <= 0.0) {
            show.setTicketPrice(movie.getTicketPrice());
        }

        // 4. Screen Schedule Overlap Conflict Check
        checkScheduleConflict(show, movie.getDuration());

        // Persist to database
        try {
            return showDAO.addShow(show);
        } catch (SQLException e) {
            System.err.println("[ShowService ERROR] Database failure adding show: " + e.getMessage());
            return false;
        }
    }

    /**
     * Checks if the proposed show conflicts with any existing shows on the same screen and date.
     * Overlap rule: (StartA < EndB) && (StartB < EndA)
     * 
     * @param candidateShow The show to be scheduled or updated
     * @param movieDuration Duration in minutes of the movie being screened
     * @throws IllegalArgumentException if an overlap conflict is detected
     */
    private void checkScheduleConflict(Show candidateShow, int movieDuration) {
        try {
            List<Show> existingShows = showDAO.getShowsByScreenAndDate(
                    candidateShow.getScreenNumber(), candidateShow.getShowDate());

            LocalDateTime candStart = LocalDateTime.of(candidateShow.getShowDate(), candidateShow.getShowTime());
            LocalDateTime candEnd = candStart.plusMinutes(movieDuration);

            for (Show existing : existingShows) {
                // If updating, ignore the record itself
                if (candidateShow.getShowId() > 0 && candidateShow.getShowId() == existing.getShowId()) {
                    continue;
                }

                // Retrieve existing movie duration
                int existingDuration = 120; // fallback default
                try {
                    Movie existMovie = movieDAO.getMovieById(existing.getMovieId());
                    if (existMovie != null) {
                        existingDuration = existMovie.getDuration();
                    }
                } catch (SQLException ignored) {
                }

                LocalDateTime existStart = LocalDateTime.of(existing.getShowDate(), existing.getShowTime());
                LocalDateTime existEnd = existStart.plusMinutes(existingDuration);

                // Check overlap condition
                if (candStart.isBefore(existEnd) && existStart.isBefore(candEnd)) {
                    String msg = String.format(
                            "Schedule conflict on Screen %d on %s! Existing show #%d ('%s') runs from %s to %s. Requested show runs from %s to %s.",
                            candidateShow.getScreenNumber(),
                            candidateShow.getShowDate(),
                            existing.getShowId(),
                            existing.getMovieTitle(),
                            existStart.toLocalTime(),
                            existEnd.toLocalTime(),
                            candStart.toLocalTime(),
                            candEnd.toLocalTime()
                    );
                    throw new IllegalArgumentException(msg);
                }
            }
        } catch (SQLException e) {
            System.err.println("[ShowService WARNING] Failed to query existing shows for overlap check: " + e.getMessage());
        }
    }

    /**
     * Retrieves a show by primary key ID.
     */
    public Show getShowById(int showId) {
        if (showId <= 0) return null;
        try {
            return showDAO.getShowById(showId);
        } catch (SQLException e) {
            System.err.println("[ShowService ERROR] Failed to fetch show #" + showId + ": " + e.getMessage());
            return null;
        }
    }

    /**
     * Retrieves all shows scheduled chronologically.
     */
    public List<Show> getAllShows() {
        try {
            return showDAO.getAllShows();
        } catch (SQLException e) {
            System.err.println("[ShowService ERROR] Failed to fetch shows: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * Retrieves all scheduled shows for a specific movie.
     */
    public List<Show> getShowsByMovieId(int movieId) {
        if (movieId <= 0) return new ArrayList<>();
        try {
            return showDAO.getShowsByMovieId(movieId);
        } catch (SQLException e) {
            System.err.println("[ShowService ERROR] Failed to fetch shows for movie #" + movieId + ": " + e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * Retrieves all scheduled shows on a specific date.
     */
    public List<Show> getShowsByDate(LocalDate date) {
        if (date == null) return new ArrayList<>();
        try {
            return showDAO.getShowsByDate(date);
        } catch (SQLException e) {
            System.err.println("[ShowService ERROR] Failed to fetch shows for date " + date + ": " + e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * Updates an existing show's details, enforcing overlap rules.
     */
    public boolean updateShow(Show show) {
        if (show == null || show.getShowId() <= 0) {
            System.err.println("[ShowService ERROR] Invalid show or show ID.");
            return false;
        }

        Movie movie;
        try {
            movie = movieDAO.getMovieById(show.getMovieId());
        } catch (SQLException e) {
            return false;
        }
        if (movie == null) {
            throw new IllegalArgumentException("Movie with ID #" + show.getMovieId() + " does not exist.");
        }

        // Validate overlap (excluding candidate itself)
        checkScheduleConflict(show, movie.getDuration());

        try {
            return showDAO.updateShow(show);
        } catch (SQLException e) {
            System.err.println("[ShowService ERROR] Failed to update show: " + e.getMessage());
            return false;
        }
    }

    /**
     * Deletes a show by ID.
     * Prevents deletion if customers have already booked tickets for this show.
     */
    public boolean deleteShow(int showId) {
        if (showId <= 0) return false;
        try {
            if (showDAO.hasBookingsForShow(showId)) {
                System.err.println("[ShowService WARNING] Cannot delete show #" + showId +
                        " because confirmed bookings exist for it.");
                return false;
            }
            return showDAO.deleteShow(showId);
        } catch (SQLException e) {
            System.err.println("[ShowService ERROR] Failed to delete show: " + e.getMessage());
            return false;
        }
    }

    /**
     * Checks if confirmed bookings exist for a show.
     */
    public boolean hasBookingsForShow(int showId) {
        try {
            return showDAO.hasBookingsForShow(showId);
        } catch (SQLException e) {
            return false;
        }
    }
}
