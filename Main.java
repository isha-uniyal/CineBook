package main;

import model.Admin;
import model.Booking;
import model.Customer;
import model.DailySalesReport;
import model.Movie;
import model.MovieSalesReport;
import model.SalesReportKPI;
import model.Show;
import model.ShowOccupancyReport;
import service.BookingService;
import service.CustomerService;
import service.MovieService;
import service.ReportService;
import service.SeatService;
import service.ShowService;
import util.ConsoleHelper;
import util.InputValidator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Scanner;
import java.util.Set;

/**
 * Main application entry point for CineBook - Movie Ticket Booking System.
 * Phase 7: Final Integration, Code Audit, Testing & Project Finalization.
 * 
 * Demonstrates:
 * - Clean Separation of Concerns across Four-Layer Architecture (Presentation -> Service -> DAO -> Database).
 * - Role-Based Access Control (RBAC) separating CUSTOMER and ADMIN portals.
 * - 2D Array Seat Matrix rendering with real-time MySQL availability.
 * - Interactive seat selection, confirmation summary, and atomic JDBC transactions.
 * - Self-service customer ticket cancellation and refund management with seat release.
 * - Multi-dimensional administrative sales and occupancy analytics.
 * - Defensive validation and robust error recovery.
 */
public class Main {
    private final Scanner scanner;
    private final CustomerService customerService;
    private final MovieService movieService;
    private final ShowService showService;
    private final BookingService bookingService;
    private final SeatService seatService;
    private final ReportService reportService;

    // Session state
    private Customer currentCustomer;
    private Admin currentAdmin;

    public Main() {
        this.scanner = new Scanner(System.in);
        this.customerService = new CustomerService();
        this.movieService = new MovieService();
        this.showService = new ShowService();
        this.bookingService = new BookingService();
        this.seatService = new SeatService();
        this.reportService = new ReportService();
    }

    public static void main(String[] args) {
        Main app = new Main();
        app.run();
    }

    /**
     * Main application lifecycle loop.
     */
    public void run() {
        boolean running = true;
        while (running) {
            displayMainMenu();
            System.out.print("Enter your choice (1-4): ");
            if (!scanner.hasNextLine()) {
                break;
            }
            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1":
                    handleCustomerRegistration();
                    break;
                case "2":
                    handleCustomerLogin();
                    break;
                case "3":
                    handleAdminLogin();
                    break;
                case "4":
                    running = false;
                    System.out.println("\n========================================================");
                    System.out.println("  Thank you for visiting CineBook. Have a great day!    ");
                    System.out.println("========================================================\n");
                    break;
                default:
                    ConsoleHelper.printError("Invalid choice! Please select an option from 1 to 4.");
                    pause();
            }
        }
    }

    // =========================================================================
    // NAVIGATION MENUS
    // =========================================================================

    private void displayMainMenu() {
        System.out.println();
        System.out.println("========================================");
        System.out.println("              C I N E B O O K           ");
        System.out.println("        Movie Ticket Booking System     ");
        System.out.println("========================================");
        System.out.println("1. Customer Registration");
        System.out.println("2. Customer Login");
        System.out.println("3. Admin Login");
        System.out.println("4. Exit");
        System.out.println("----------------------------------------");
    }

    private void displayCustomerMenu() {
        System.out.println();
        System.out.println("========================================");
        System.out.println("           CUSTOMER DASHBOARD           ");
        System.out.println("========================================");
        System.out.printf("Logged in as: %s (%s)%n", currentCustomer.getName(), currentCustomer.getEmail());
        System.out.println("1.  View My Profile");
        System.out.println("2.  Browse All Movies");
        System.out.println("3.  Search Movies by Title");
        System.out.println("4.  Filter Movies by Genre");
        System.out.println("5.  Sort Movies (Title / Rating / Price / Duration)");
        System.out.println("6.  View All Scheduled Shows");
        System.out.println("7.  View Shows by Movie");
        System.out.println("8.  View Shows by Date");
        System.out.println("9.  Book Movie Tickets (Seat Selection & Booking)");
        System.out.println("10. Cancel Movie Ticket");
        System.out.println("11. My Booking History");
        System.out.println("12. Logout");
        System.out.println("----------------------------------------");
    }

    private void displayAdminMenu() {
        System.out.println();
        System.out.println("========================================");
        System.out.println("             ADMIN DASHBOARD            ");
        System.out.println("========================================");
        System.out.printf("Logged in as: %s [System Administrator]%n", currentAdmin.getName());
        System.out.println("1.  Add New Movie");
        System.out.println("2.  View All Movies");
        System.out.println("3.  Search Movie by ID");
        System.out.println("4.  Search Movie by Title");
        System.out.println("5.  Update Movie Details");
        System.out.println("6.  Delete Movie");
        System.out.println("7.  Sort Movies (Title / Rating / Price / Duration)");
        System.out.println("8.  Schedule New Show (with Overlap Conflict Check)");
        System.out.println("9.  View All Scheduled Shows");
        System.out.println("10. View Shows by Movie");
        System.out.println("11. Delete Show");
        System.out.println("12. Manage Bookings & Cancellations");
        System.out.println("13. Sales & Revenue Reports");
        System.out.println("14. Logout");
        System.out.println("----------------------------------------");
    }

    // =========================================================================
    // AUTHENTICATION WORKFLOWS
    // =========================================================================

    private void handleCustomerRegistration() {
        ConsoleHelper.printHeader("CUSTOMER REGISTRATION");
        System.out.println("Create a new CineBook customer account.\n");

        System.out.print("Enter Full Name: ");
        String name = scanner.nextLine().trim();
        if (name.isEmpty()) {
            ConsoleHelper.printError("Name cannot be blank.");
            pause();
            return;
        }

        System.out.print("Enter Email Address: ");
        String email = scanner.nextLine().trim();
        if (!InputValidator.isValidEmail(email)) {
            ConsoleHelper.printError("Invalid email format (e.g. user@example.com).");
            pause();
            return;
        }

        if (customerService.emailExists(email)) {
            ConsoleHelper.printError("An account with email '" + email + "' is already registered. Please login.");
            pause();
            return;
        }

        System.out.print("Enter Password (minimum 4 characters): ");
        String password = scanner.nextLine().trim();
        if (!InputValidator.isValidPassword(password)) {
            ConsoleHelper.printError("Password must be at least 4 characters long.");
            pause();
            return;
        }

        System.out.print("Confirm Password: ");
        String confirmPassword = scanner.nextLine().trim();
        if (!password.equals(confirmPassword)) {
            ConsoleHelper.printError("Passwords do not match. Registration aborted.");
            pause();
            return;
        }

        try {
            Customer registered = customerService.registerCustomer(name, email, password, confirmPassword);
            ConsoleHelper.printSuccess("Registration successful!");
            System.out.println("Assigned Customer ID: #" + registered.getUserId());
            System.out.println("You can now login with your credentials.");
        } catch (Exception e) {
            ConsoleHelper.printError("Registration failed: " + e.getMessage());
        }
        pause();
    }

    private void handleCustomerLogin() {
        ConsoleHelper.printHeader("CUSTOMER LOGIN");

        System.out.print("Enter Registered Email: ");
        String email = scanner.nextLine().trim();

        System.out.print("Enter Password: ");
        String password = scanner.nextLine().trim();

        try {
            Customer customer = customerService.loginCustomer(email, password);
            if (customer != null) {
                this.currentCustomer = customer;
                ConsoleHelper.printSuccess("Welcome back, " + customer.getName() + "!");
                customerDashboardLoop();
            } else {
                ConsoleHelper.printError("Invalid email or password. Please try again.");
                pause();
            }
        } catch (SecurityException se) {
            ConsoleHelper.printWarning(se.getMessage());
            pause();
        } catch (Exception e) {
            ConsoleHelper.printError("Login error: " + e.getMessage());
            pause();
        }
    }

    private void handleAdminLogin() {
        ConsoleHelper.printHeader("ADMINISTRATOR LOGIN");

        System.out.print("Enter Admin Email: ");
        String email = scanner.nextLine().trim();

        System.out.print("Enter Admin Password: ");
        String password = scanner.nextLine().trim();

        try {
            Admin admin = customerService.loginAdmin(email, password);
            if (admin != null) {
                this.currentAdmin = admin;
                ConsoleHelper.printSuccess("Admin authentication successful. Welcome, " + admin.getName() + "!");
                adminDashboardLoop();
            } else {
                ConsoleHelper.printError("Invalid admin credentials. Access denied.");
                pause();
            }
        } catch (SecurityException se) {
            ConsoleHelper.printError(se.getMessage());
            pause();
        } catch (Exception e) {
            ConsoleHelper.printError("Admin login error: " + e.getMessage());
            pause();
        }
    }

    // =========================================================================
    // CUSTOMER DASHBOARD WORKFLOWS
    // =========================================================================

    private void customerDashboardLoop() {
        boolean inSession = true;
        while (inSession) {
            displayCustomerMenu();
            System.out.print("Enter your choice (1-12): ");
            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1":
                    viewCustomerProfile();
                    break;
                case "2":
                    browseAllMovies();
                    break;
                case "3":
                    searchMoviesByTitle();
                    break;
                case "4":
                    filterMoviesByGenre();
                    break;
                case "5":
                    sortMoviesSubmenu();
                    break;
                case "6":
                    viewAllShows();
                    break;
                case "7":
                    viewShowsByMovie();
                    break;
                case "8":
                    viewShowsByDate();
                    break;
                case "9":
                    handleBookTickets();
                    break;
                case "10":
                    handleCustomerCancelTicket();
                    break;
                case "11":
                    handleViewCustomerBookingHistory();
                    break;
                case "12":
                    inSession = false;
                    this.currentCustomer = null;
                    ConsoleHelper.printInfo("Logged out successfully. Returning to main menu.");
                    pause();
                    break;
                default:
                    ConsoleHelper.printError("Invalid choice! Please select 1 to 12.");
                    pause();
            }
        }
    }

    private void viewCustomerProfile() {
        ConsoleHelper.printHeader("MY CUSTOMER PROFILE");
        System.out.println("Customer ID       : #" + currentCustomer.getUserId());
        System.out.println("Name              : " + currentCustomer.getName());
        System.out.println("Email             : " + currentCustomer.getEmail());
        System.out.println("Account Role      : " + currentCustomer.getRoleDisplayName());
        System.out.println("Member Since      : " + currentCustomer.getRegistrationDate());
        pause();
    }

    private void browseAllMovies() {
        ConsoleHelper.printHeader("BROWSE ALL MOVIES");
        List<Movie> movies = movieService.getAllMovies();
        printMovieTable(movies);
        pause();
    }

    private void searchMoviesByTitle() {
        ConsoleHelper.printHeader("SEARCH MOVIES BY TITLE");
        System.out.print("Enter movie title or keyword: ");
        String query = scanner.nextLine().trim();
        List<Movie> results = movieService.searchMoviesByTitle(query);
        System.out.printf("Found %d matching movie(s):%n", results.size());
        printMovieTable(results);
        pause();
    }

    private void filterMoviesByGenre() {
        ConsoleHelper.printHeader("FILTER MOVIES BY GENRE");
        System.out.print("Enter genre keyword (e.g. Sci-Fi, Action, Drama): ");
        String genre = scanner.nextLine().trim();
        List<Movie> results = movieService.getMoviesByGenre(genre);
        System.out.printf("Found %d movie(s) matching genre '%s':%n", results.size(), genre);
        printMovieTable(results);
        pause();
    }

    private void sortMoviesSubmenu() {
        ConsoleHelper.printHeader("SORT MOVIES");
        List<Movie> movies = movieService.getAllMovies();
        if (movies.isEmpty()) {
            ConsoleHelper.printWarning("No movies in catalog to sort.");
            pause();
            return;
        }

        System.out.println("Choose sorting policy:");
        System.out.println("1. Title (A-Z) [Natural Comparable order]");
        System.out.println("2. Rating (Highest first) [BY_RATING Comparator]");
        System.out.println("3. Price (Cheapest first) [BY_PRICE Comparator]");
        System.out.println("4. Duration (Shortest first) [BY_DURATION Comparator]");
        System.out.print("Enter sorting choice (1-4): ");
        String sortChoice = scanner.nextLine().trim();

        List<Movie> sorted;
        switch (sortChoice) {
            case "1":
                sorted = movieService.sortMoviesByTitle(movies);
                ConsoleHelper.printSubHeader("Sorted Alphabetically by Title (Comparable)");
                break;
            case "2":
                sorted = movieService.sortMoviesByRating(movies);
                ConsoleHelper.printSubHeader("Sorted by Rating (Highest First)");
                break;
            case "3":
                sorted = movieService.sortMoviesByPrice(movies);
                ConsoleHelper.printSubHeader("Sorted by Ticket Price (Cheapest First)");
                break;
            case "4":
                sorted = movieService.sortMoviesByDuration(movies);
                ConsoleHelper.printSubHeader("Sorted by Runtime Duration (Shortest First)");
                break;
            default:
                ConsoleHelper.printError("Invalid sorting option.");
                pause();
                return;
        }
        printMovieTable(sorted);
        pause();
    }

    private void viewAllShows() {
        ConsoleHelper.printHeader("ALL SCHEDULED SHOWS");
        List<Show> shows = showService.getAllShows();
        printShowTable(shows);
        pause();
    }

    private void viewShowsByMovie() {
        ConsoleHelper.printHeader("VIEW SHOWS BY MOVIE");
        List<Movie> movies = movieService.getAllMovies();
        printMovieTable(movies);

        System.out.print("\nEnter Movie ID to view screening times: ");
        String input = scanner.nextLine().trim();
        try {
            int movieId = Integer.parseInt(input);
            Movie movie = movieService.getMovieById(movieId);
            if (movie == null) {
                ConsoleHelper.printError("Movie #" + movieId + " not found.");
            } else {
                List<Show> shows = showService.getShowsByMovieId(movieId);
                System.out.printf("%nScreenings for '%s' (%d mins, %s):%n", movie.getTitle(), movie.getDuration(), movie.getLanguage());
                printShowTable(shows);
            }
        } catch (NumberFormatException e) {
            ConsoleHelper.printError("Please enter a valid numeric Movie ID.");
        }
        pause();
    }

    private void viewShowsByDate() {
        ConsoleHelper.printHeader("VIEW SHOWS BY DATE");
        System.out.print("Enter screening date (YYYY-MM-DD): ");
        String dateStr = scanner.nextLine().trim();
        LocalDate date = InputValidator.parseDate(dateStr);
        if (date == null) {
            ConsoleHelper.printError("Invalid date format. Please use YYYY-MM-DD (e.g. 2026-12-01).");
            pause();
            return;
        }

        List<Show> shows = showService.getShowsByDate(date);
        System.out.printf("%nShows scheduled on %s:%n", date);
        printShowTable(shows);
        pause();
    }

    // =========================================================================
    // PHASE 5: TICKET BOOKING & SEAT SELECTION WORKFLOW
    // =========================================================================

    /**
     * Interactive customer workflow for booking movie tickets.
     */
    private void handleBookTickets() {
        ConsoleHelper.printHeader("BOOK MOVIE TICKETS");

        // Step 1: Browse available movies
        List<Movie> movies = movieService.getAllMovies();
        if (movies.isEmpty()) {
            ConsoleHelper.printWarning("No movies currently available in the catalog.");
            pause();
            return;
        }

        System.out.println("Select a movie to book tickets for:\n");
        printMovieTable(movies);

        System.out.print("\nEnter Movie ID [or 0 to cancel]: ");
        int movieId;
        try {
            movieId = Integer.parseInt(scanner.nextLine().trim());
            if (movieId == 0) {
                ConsoleHelper.printInfo("Booking aborted.");
                pause();
                return;
            }
        } catch (NumberFormatException e) {
            ConsoleHelper.printError("Invalid numeric Movie ID.");
            pause();
            return;
        }

        Movie selectedMovie = movieService.getMovieById(movieId);
        if (selectedMovie == null) {
            ConsoleHelper.printError("Movie #" + movieId + " does not exist.");
            pause();
            return;
        }

        // Step 2: Display upcoming shows for that movie
        List<Show> shows = showService.getShowsByMovieId(movieId);
        if (shows.isEmpty()) {
            ConsoleHelper.printWarning("No upcoming shows currently scheduled for '" + selectedMovie.getTitle() + "'.");
            pause();
            return;
        }

        System.out.printf("%nAvailable screenings for '%s':%n", selectedMovie.getTitle());
        printShowTable(shows);

        // Step 3: Select a show
        System.out.print("\nEnter Show ID to book [or 0 to cancel]: ");
        int showId;
        try {
            showId = Integer.parseInt(scanner.nextLine().trim());
            if (showId == 0) {
                ConsoleHelper.printInfo("Booking aborted.");
                pause();
                return;
            }
        } catch (NumberFormatException e) {
            ConsoleHelper.printError("Invalid numeric Show ID.");
            pause();
            return;
        }

        Show selectedShow = showService.getShowById(showId);
        if (selectedShow == null || selectedShow.getMovieId() != movieId) {
            ConsoleHelper.printError("Show #" + showId + " does not belong to '" + selectedMovie.getTitle() + "'.");
            pause();
            return;
        }

        // Verify show is not in the past
        LocalDateTime showDateTime = LocalDateTime.of(selectedShow.getShowDate(), selectedShow.getShowTime());
        if (showDateTime.isBefore(LocalDateTime.now())) {
            ConsoleHelper.printError("This screening has already taken place or started. Please choose a future show.");
            pause();
            return;
        }

        // Step 4: Display current 2D seat layout with real-time MySQL availability
        Set<String> bookedSeats = bookingService.getReservedSeats(selectedShow.getShowId());
        System.out.printf("%n--- THEATRE SEAT LAYOUT (Screen %d) ---%n", selectedShow.getScreenNumber());
        seatService.displaySeatLayout(selectedShow.getTotalSeats(), bookedSeats);

        // Step 5: Seat selection
        System.out.print("Enter seat code(s) to book, separated by commas (e.g. A1, A2, B3) [or 'cancel']: ");
        String seatInput = scanner.nextLine().trim();
        if ("cancel".equalsIgnoreCase(seatInput)) {
            ConsoleHelper.printInfo("Booking cancelled by customer. No seats were reserved.");
            pause();
            return;
        }

        List<String> selectedSeats;
        try {
            selectedSeats = seatService.parseAndValidateSeats(seatInput, selectedShow.getTotalSeats(), bookedSeats);
        } catch (IllegalArgumentException iae) {
            ConsoleHelper.printError(iae.getMessage());
            pause();
            return;
        }

        // Step 6: Price calculation
        double ticketPrice = selectedShow.getTicketPrice();
        double totalAmount = bookingService.calculateTotalPrice(selectedSeats.size(), ticketPrice);

        // Step 7: Booking Summary & Customer Confirmation
        System.out.println();
        System.out.println("========================================");
        System.out.println("            BOOKING SUMMARY             ");
        System.out.println("========================================");
        System.out.printf("Movie            : %s%n", selectedMovie.getTitle());
        System.out.printf("Show Date        : %s%n", selectedShow.getFormattedDate());
        System.out.printf("Show Time        : %s%n", selectedShow.getFormattedTime());
        System.out.printf("Screen           : Screen %d%n", selectedShow.getScreenNumber());
        System.out.printf("Selected Seats   : %s%n", String.join(", ", selectedSeats));
        System.out.printf("Number of Seats  : %d%n", selectedSeats.size());
        System.out.printf("Price Per Ticket : Rs. %.2f%n", ticketPrice);
        System.out.printf("Total Amount     : Rs. %.2f%n", totalAmount);
        System.out.println("========================================");

        System.out.print("Confirm booking? (yes/no): ");
        String confirm = scanner.nextLine().trim();

        if (!"yes".equalsIgnoreCase(confirm) && !"y".equalsIgnoreCase(confirm)) {
            ConsoleHelper.printInfo("Booking cancelled by customer. No seats were reserved.");
            pause();
            return;
        }

        // Step 8: Execute atomic JDBC booking transaction
        try {
            Booking confirmedBooking = bookingService.bookTickets(
                    currentCustomer.getUserId(),
                    currentCustomer.getName(),
                    selectedShow.getShowId(),
                    selectedSeats
            );

            // Step 9: Display confirmed booking receipt
            System.out.println(bookingService.generateTicketReceipt(confirmedBooking));
            ConsoleHelper.printSuccess("Booking confirmed! Your tickets have been reserved.");

        } catch (IllegalStateException ise) {
            // Concurrency duplicate seat detection (MySQL error 1062)
            ConsoleHelper.printError(ise.getMessage());
        } catch (Exception e) {
            ConsoleHelper.printError("Booking failed: " + e.getMessage());
        }
        pause();
    }

    /**
     * Executes the customer ticket cancellation workflow.
     */
    private void handleCustomerCancelTicket() {
        ConsoleHelper.printHeader("CANCEL MOVIE TICKET");

        List<Booking> myBookings = bookingService.getCustomerBookings(currentCustomer.getUserId());
        List<Booking> activeBookings = myBookings.stream()
                .filter(b -> "CONFIRMED".equalsIgnoreCase(b.getStatus()))
                .toList();

        if (activeBookings.isEmpty()) {
            ConsoleHelper.printInfo("You have no active confirmed bookings eligible for cancellation.");
            pause();
            return;
        }

        System.out.printf("You have %d active confirmed booking(s):%n%n", activeBookings.size());
        printBookingTable(activeBookings, false);

        System.out.print("\nEnter Booking ID to cancel [or '0' to abort]: ");
        String bookingId = scanner.nextLine().trim();

        if ("0".equals(bookingId) || bookingId.isEmpty()) {
            ConsoleHelper.printInfo("Cancellation aborted.");
            pause();
            return;
        }

        Booking targetBooking = bookingService.getBookingById(bookingId);
        if (targetBooking == null) {
            ConsoleHelper.printError("Booking ID '" + bookingId + "' not found.");
            pause();
            return;
        }

        if (targetBooking.getUserId() != currentCustomer.getUserId()) {
            ConsoleHelper.printError("Unauthorized: You can only cancel your own bookings.");
            pause();
            return;
        }

        if (!"CONFIRMED".equalsIgnoreCase(targetBooking.getStatus())) {
            ConsoleHelper.printError("Booking '" + bookingId + "' is already " + targetBooking.getStatus() + ".");
            pause();
            return;
        }

        if (!bookingService.isCancellationAllowed(targetBooking)) {
            ConsoleHelper.printError("Cannot cancel ticket: The screening has already started or taken place (" +
                    targetBooking.getFormattedDate() + " " + targetBooking.getFormattedTime() + ").");
            pause();
            return;
        }

        BigDecimal refundAmount = bookingService.calculateRefund(targetBooking);

        System.out.println();
        System.out.println("========================================");
        System.out.println("          CANCELLATION SUMMARY          ");
        System.out.println("========================================");
        System.out.printf("Booking ID       : %s%n", targetBooking.getBookingId());
        System.out.printf("Movie Title      : %s%n", targetBooking.getMovieTitle());
        System.out.printf("Screening Date   : %s%n", targetBooking.getFormattedDate());
        System.out.printf("Screening Time   : %s%n", targetBooking.getFormattedTime());
        System.out.printf("Screen Number    : Screen %d%n", targetBooking.getScreenNumber());
        System.out.printf("Seats to Release : %s (%d seats)%n", targetBooking.getSeatsCommaSeparated(), targetBooking.getSeatNumbers().size());
        System.out.printf("Original Total   : Rs. %.2f%n", targetBooking.getTotalAmount());
        System.out.printf("Refund Rate      : 100%% Full Refund%n");
        System.out.printf("Refund Amount    : Rs. %.2f%n", refundAmount.doubleValue());
        System.out.println("========================================");

        System.out.print("Are you sure you want to cancel this booking? (yes/no): ");
        String confirm = scanner.nextLine().trim();

        if (!"yes".equalsIgnoreCase(confirm) && !"y".equalsIgnoreCase(confirm)) {
            ConsoleHelper.printInfo("Cancellation aborted. Your tickets remain confirmed.");
            pause();
            return;
        }

        try {
            Booking cancelled = bookingService.cancelBooking(targetBooking.getBookingId(), currentCustomer.getUserId());
            System.out.println(bookingService.generateCancellationReceipt(cancelled, refundAmount));
            ConsoleHelper.printSuccess("Booking cancelled successfully! Your seats have been released.");
        } catch (Exception e) {
            ConsoleHelper.printError("Cancellation failed: " + e.getMessage());
        }
        pause();
    }

    /**
     * Displays all booking records for the logged-in customer.
     */
    private void handleViewCustomerBookingHistory() {
        ConsoleHelper.printHeader("MY BOOKING HISTORY");
        List<Booking> myBookings = bookingService.getCustomerBookings(currentCustomer.getUserId());

        if (myBookings.isEmpty()) {
            ConsoleHelper.printInfo("You have not booked any tickets yet. Browse our movies to make your first booking!");
            pause();
            return;
        }

        System.out.printf("Displaying %d booking record(s) for %s:%n%n", myBookings.size(), currentCustomer.getName());
        printBookingTable(myBookings, false);

        long confirmedCount = myBookings.stream().filter(b -> "CONFIRMED".equalsIgnoreCase(b.getStatus())).count();
        long cancelledCount = myBookings.stream().filter(b -> "CANCELLED".equalsIgnoreCase(b.getStatus())).count();
        double totalSpent = myBookings.stream().filter(b -> "CONFIRMED".equalsIgnoreCase(b.getStatus())).mapToDouble(Booking::getTotalAmount).sum();
        double totalRefunded = myBookings.stream().filter(b -> "CANCELLED".equalsIgnoreCase(b.getStatus())).mapToDouble(Booking::getRefundAmount).sum();

        System.out.println("\n-----------------------------------------------------------------------------------------------------------------------------");
        System.out.printf("Summary: Total Bookings: %d | Confirmed: %d | Cancelled: %d | Active Spending: Rs. %.2f | Total Refunded: Rs. %.2f%n",
                myBookings.size(), confirmedCount, cancelledCount, totalSpent, totalRefunded);
        System.out.println("-----------------------------------------------------------------------------------------------------------------------------");
        pause();
    }

    // =========================================================================
    // ADMIN DASHBOARD WORKFLOWS
    // =========================================================================

    private void adminDashboardLoop() {
        boolean inSession = true;
        while (inSession) {
            displayAdminMenu();
            System.out.print("Enter your choice (1-14): ");
            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1":
                    handleAdminAddMovie();
                    break;
                case "2":
                    browseAllMovies();
                    break;
                case "3":
                    handleAdminSearchMovieById();
                    break;
                case "4":
                    searchMoviesByTitle();
                    break;
                case "5":
                    handleAdminUpdateMovie();
                    break;
                case "6":
                    handleAdminDeleteMovie();
                    break;
                case "7":
                    sortMoviesSubmenu();
                    break;
                case "8":
                    handleAdminScheduleShow();
                    break;
                case "9":
                    viewAllShows();
                    break;
                case "10":
                    viewShowsByMovie();
                    break;
                case "11":
                    handleAdminDeleteShow();
                    break;
                case "12":
                    handleAdminManageBookings();
                    break;
                case "13":
                    handleAdminReports();
                    break;
                case "14":
                    inSession = false;
                    this.currentAdmin = null;
                    ConsoleHelper.printInfo("Admin logged out successfully. Returning to main menu.");
                    pause();
                    break;
                default:
                    ConsoleHelper.printError("Invalid choice! Please select 1 to 14.");
                    pause();
            }
        }
    }

    private void handleAdminAddMovie() {
        ConsoleHelper.printHeader("ADD NEW MOVIE");

        System.out.print("Enter Movie Title: ");
        String title = scanner.nextLine().trim();
        if (title.isEmpty()) {
            ConsoleHelper.printError("Movie title cannot be blank.");
            pause();
            return;
        }

        System.out.print("Enter Genre (e.g. Action, Sci-Fi, Comedy): ");
        String genre = scanner.nextLine().trim();
        if (genre.isEmpty()) {
            ConsoleHelper.printError("Genre cannot be blank.");
            pause();
            return;
        }

        System.out.print("Enter Duration in minutes (e.g. 150): ");
        int duration;
        try {
            duration = Integer.parseInt(scanner.nextLine().trim());
            if (duration <= 0) {
                ConsoleHelper.printError("Duration must be a positive integer.");
                pause();
                return;
            }
        } catch (NumberFormatException e) {
            ConsoleHelper.printError("Invalid number for duration.");
            pause();
            return;
        }

        System.out.print("Enter Language (e.g. English, Hindi): ");
        String language = scanner.nextLine().trim();
        if (language.isEmpty()) {
            ConsoleHelper.printError("Language cannot be blank.");
            pause();
            return;
        }

        System.out.print("Enter Rating out of 10.0 (e.g. 8.5): ");
        double rating;
        try {
            rating = Double.parseDouble(scanner.nextLine().trim());
            if (rating < 0.0 || rating > 10.0) {
                ConsoleHelper.printError("Rating must be between 0.0 and 10.0.");
                pause();
                return;
            }
        } catch (NumberFormatException e) {
            ConsoleHelper.printError("Invalid decimal format for rating.");
            pause();
            return;
        }

        System.out.print("Enter Base Ticket Price in INR (e.g. 250.00): ");
        double price;
        try {
            price = Double.parseDouble(scanner.nextLine().trim());
            if (price <= 0.0) {
                ConsoleHelper.printError("Ticket price must be positive.");
                pause();
                return;
            }
        } catch (NumberFormatException e) {
            ConsoleHelper.printError("Invalid decimal format for ticket price.");
            pause();
            return;
        }

        Movie movie = new Movie(title, genre, duration, language, rating, price);
        try {
            boolean success = movieService.addMovie(movie);
            if (success) {
                ConsoleHelper.printSuccess("Movie added successfully to catalog!");
                System.out.println("Assigned Movie ID: #" + movie.getMovieId());
            } else {
                ConsoleHelper.printError("Failed to add movie.");
            }
        } catch (Exception e) {
            ConsoleHelper.printError("Error adding movie: " + e.getMessage());
        }
        pause();
    }

    private void handleAdminSearchMovieById() {
        ConsoleHelper.printHeader("SEARCH MOVIE BY ID");
        System.out.print("Enter Movie ID: ");
        try {
            int movieId = Integer.parseInt(scanner.nextLine().trim());
            Movie movie = movieService.getMovieById(movieId);
            if (movie != null) {
                System.out.println("\nMovie Found:");
                System.out.println("ID           : " + movie.getMovieId());
                System.out.println("Title        : " + movie.getTitle());
                System.out.println("Genre        : " + movie.getGenre());
                System.out.println("Duration     : " + movie.getDuration() + " minutes");
                System.out.println("Language     : " + movie.getLanguage());
                System.out.printf("Rating       : %.1f / 10.0%n", movie.getRating());
                System.out.printf("Ticket Price : Rs. %.2f%n", movie.getTicketPrice());
            } else {
                ConsoleHelper.printError("Movie #" + movieId + " does not exist.");
            }
        } catch (NumberFormatException e) {
            ConsoleHelper.printError("Please enter a valid numeric ID.");
        }
        pause();
    }

    private void handleAdminUpdateMovie() {
        ConsoleHelper.printHeader("UPDATE MOVIE DETAILS");
        System.out.print("Enter Movie ID to update: ");
        try {
            int movieId = Integer.parseInt(scanner.nextLine().trim());
            Movie existing = movieService.getMovieById(movieId);
            if (existing == null) {
                ConsoleHelper.printError("Movie #" + movieId + " not found.");
                pause();
                return;
            }

            System.out.println("\nCurrent Movie Details:");
            System.out.println(existing.getDisplayDetails());
            System.out.println("\n(Press [ENTER] without typing to keep existing value)");

            System.out.print("Enter New Title [" + existing.getTitle() + "]: ");
            String title = scanner.nextLine().trim();
            if (!title.isEmpty()) existing.setTitle(title);

            System.out.print("Enter New Genre [" + existing.getGenre() + "]: ");
            String genre = scanner.nextLine().trim();
            if (!genre.isEmpty()) existing.setGenre(genre);

            System.out.print("Enter New Duration [" + existing.getDuration() + " mins]: ");
            String durStr = scanner.nextLine().trim();
            if (!durStr.isEmpty()) existing.setDuration(Integer.parseInt(durStr));

            System.out.print("Enter New Language [" + existing.getLanguage() + "]: ");
            String lang = scanner.nextLine().trim();
            if (!lang.isEmpty()) existing.setLanguage(lang);

            System.out.print("Enter New Rating [" + existing.getRating() + "]: ");
            String ratingStr = scanner.nextLine().trim();
            if (!ratingStr.isEmpty()) existing.setRating(Double.parseDouble(ratingStr));

            System.out.print("Enter New Ticket Price [Rs. " + existing.getTicketPrice() + "]: ");
            String priceStr = scanner.nextLine().trim();
            if (!priceStr.isEmpty()) existing.setTicketPrice(Double.parseDouble(priceStr));

            boolean success = movieService.updateMovie(existing);
            if (success) {
                ConsoleHelper.printSuccess("Movie details updated successfully!");
            } else {
                ConsoleHelper.printError("Failed to update movie record.");
            }
        } catch (Exception e) {
            ConsoleHelper.printError("Update error: " + e.getMessage());
        }
        pause();
    }

    private void handleAdminDeleteMovie() {
        ConsoleHelper.printHeader("DELETE MOVIE");
        System.out.print("Enter Movie ID to delete: ");
        try {
            int movieId = Integer.parseInt(scanner.nextLine().trim());
            Movie movie = movieService.getMovieById(movieId);
            if (movie == null) {
                ConsoleHelper.printError("Movie #" + movieId + " not found.");
                pause();
                return;
            }

            if (movieService.hasBookingsForMovie(movieId)) {
                ConsoleHelper.printWarning("Cannot delete movie '" + movie.getTitle() +
                        "' because customer bookings exist for its shows.");
                System.out.println("Please cancel or archive bookings before deleting.");
                pause();
                return;
            }

            System.out.printf("Are you sure you want to delete '%s' (ID #%d)? (yes/no): ", movie.getTitle(), movieId);
            String confirm = scanner.nextLine().trim();
            if ("yes".equalsIgnoreCase(confirm) || "y".equalsIgnoreCase(confirm)) {
                boolean deleted = movieService.deleteMovie(movieId);
                if (deleted) {
                    ConsoleHelper.printSuccess("Movie deleted successfully.");
                } else {
                    ConsoleHelper.printError("Failed to delete movie.");
                }
            } else {
                ConsoleHelper.printInfo("Deletion cancelled.");
            }
        } catch (NumberFormatException e) {
            ConsoleHelper.printError("Invalid Movie ID format.");
        }
        pause();
    }

    private void handleAdminScheduleShow() {
        ConsoleHelper.printHeader("SCHEDULE NEW SHOW");

        List<Movie> movies = movieService.getAllMovies();
        if (movies.isEmpty()) {
            ConsoleHelper.printWarning("Please add movies to the catalog first.");
            pause();
            return;
        }

        printMovieTable(movies);

        System.out.print("\nEnter Movie ID to schedule: ");
        int movieId;
        try {
            movieId = Integer.parseInt(scanner.nextLine().trim());
        } catch (NumberFormatException e) {
            ConsoleHelper.printError("Invalid Movie ID.");
            pause();
            return;
        }

        Movie movie = movieService.getMovieById(movieId);
        if (movie == null) {
            ConsoleHelper.printError("Movie #" + movieId + " does not exist.");
            pause();
            return;
        }

        System.out.print("Enter Show Date (YYYY-MM-DD): ");
        LocalDate showDate = InputValidator.parseDate(scanner.nextLine().trim());
        if (showDate == null) {
            ConsoleHelper.printError("Invalid date format. Use YYYY-MM-DD.");
            pause();
            return;
        }

        System.out.print("Enter Show Time (HH:mm, 24-hr format, e.g. 14:30 or 18:00): ");
        LocalTime showTime = InputValidator.parseTime(scanner.nextLine().trim());
        if (showTime == null) {
            ConsoleHelper.printError("Invalid time format. Use HH:mm (e.g. 19:30).");
            pause();
            return;
        }

        System.out.print("Enter Screen Number (e.g. 1, 2, 3): ");
        int screenNumber;
        try {
            screenNumber = Integer.parseInt(scanner.nextLine().trim());
            if (screenNumber <= 0) {
                ConsoleHelper.printError("Screen number must be positive.");
                pause();
                return;
            }
        } catch (NumberFormatException e) {
            ConsoleHelper.printError("Invalid screen number.");
            pause();
            return;
        }

        int totalSeats;
        try {
            System.out.print("Enter Total Seat Capacity [Press Enter for default 20]: ");
            String seatStr = scanner.nextLine().trim();
            totalSeats = seatStr.isEmpty() ? 20 : Integer.parseInt(seatStr);
            if (totalSeats <= 0) {
                ConsoleHelper.printError("Total seat capacity must be a positive integer.");
                pause();
                return;
            }
        } catch (NumberFormatException e) {
            ConsoleHelper.printError("Invalid numeric seat capacity.");
            pause();
            return;
        }

        double ticketPrice;
        try {
            System.out.printf("Enter Ticket Price [Press Enter for movie default Rs. %.2f]: ", movie.getTicketPrice());
            String priceStr = scanner.nextLine().trim();
            ticketPrice = priceStr.isEmpty() ? movie.getTicketPrice() : Double.parseDouble(priceStr);
            if (ticketPrice < 0.0) {
                ConsoleHelper.printError("Ticket price cannot be negative.");
                pause();
                return;
            }
        } catch (NumberFormatException e) {
            ConsoleHelper.printError("Invalid decimal format for ticket price.");
            pause();
            return;
        }

        Show newShow;
        try {
            newShow = new Show(0, movieId, movie.getTitle(), showDate, showTime, screenNumber, totalSeats, ticketPrice);
        } catch (IllegalArgumentException iae) {
            ConsoleHelper.printError(iae.getMessage());
            pause();
            return;
        }

        try {
            boolean success = showService.addShow(newShow);
            if (success) {
                ConsoleHelper.printSuccess("Show scheduled successfully!");
                System.out.printf("Show #%d: '%s' on Screen %d at %s %s%n",
                        newShow.getShowId(), movie.getTitle(), screenNumber, showDate, showTime);
            } else {
                ConsoleHelper.printError("Could not schedule show.");
            }
        } catch (IllegalArgumentException iae) {
            ConsoleHelper.printError(iae.getMessage());
        } catch (Exception e) {
            ConsoleHelper.printError("Unexpected scheduling error: " + e.getMessage());
        }
        pause();
    }

    private void handleAdminDeleteShow() {
        ConsoleHelper.printHeader("DELETE SHOW");
        System.out.print("Enter Show ID to delete: ");
        try {
            int showId = Integer.parseInt(scanner.nextLine().trim());
            Show show = showService.getShowById(showId);
            if (show == null) {
                ConsoleHelper.printError("Show #" + showId + " does not exist.");
                pause();
                return;
            }

            if (showService.hasBookingsForShow(showId)) {
                ConsoleHelper.printWarning("Cannot delete show #" + showId +
                        " because confirmed customer bookings exist for it.");
                pause();
                return;
            }

            System.out.printf("Confirm delete show #%d ('%s' on Screen %d at %s %s)? (yes/no): ",
                    showId, show.getMovieTitle(), show.getScreenNumber(), show.getFormattedDate(), show.getFormattedTime());
            String confirm = scanner.nextLine().trim();
            if ("yes".equalsIgnoreCase(confirm) || "y".equalsIgnoreCase(confirm)) {
                boolean deleted = showService.deleteShow(showId);
                if (deleted) {
                    ConsoleHelper.printSuccess("Show deleted successfully.");
                } else {
                    ConsoleHelper.printError("Failed to delete show.");
                }
            } else {
                ConsoleHelper.printInfo("Show deletion cancelled.");
            }
        } catch (NumberFormatException e) {
            ConsoleHelper.printError("Invalid numeric ID format.");
        }
        pause();
    }

    private void handleAdminViewAllBookings() {
        ConsoleHelper.printHeader("ALL CUSTOMER BOOKINGS (ADMIN VIEW)");
        List<Booking> allBookings = bookingService.getAllBookings();

        if (allBookings.isEmpty()) {
            ConsoleHelper.printInfo("No customer bookings recorded in the system.");
            pause();
            return;
        }

        System.out.printf("Displaying %d total booking record(s):%n%n", allBookings.size());
        printBookingTable(allBookings, true);

        double totalConfirmedRevenue = allBookings.stream()
                .filter(b -> "CONFIRMED".equalsIgnoreCase(b.getStatus()))
                .mapToDouble(Booking::getTotalAmount).sum();
        double totalRefunds = allBookings.stream()
                .filter(b -> "CANCELLED".equalsIgnoreCase(b.getStatus()))
                .mapToDouble(Booking::getRefundAmount).sum();

        System.out.printf("%nTotal Bookings: %d | Confirmed Revenue: Rs. %.2f | Total Refunds: Rs. %.2f%n",
                allBookings.size(), totalConfirmedRevenue, totalRefunds);
        pause();
    }

    private void handleAdminManageBookings() {
        boolean managing = true;
        while (managing) {
            System.out.println();
            System.out.println("========================================");
            System.out.println("   MANAGE BOOKINGS & CANCELLATIONS      ");
            System.out.println("========================================");
            System.out.println("1. View All Bookings (Confirmed & Cancelled)");
            System.out.println("2. View Confirmed Bookings Only");
            System.out.println("3. View Cancelled Bookings Only");
            System.out.println("4. Search Booking by ID");
            System.out.println("5. Cancel Booking (Administrative Override)");
            System.out.println("6. Return to Admin Dashboard");
            System.out.println("----------------------------------------");
            System.out.print("Enter your choice (1-6): ");
            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1":
                    handleAdminViewAllBookings();
                    break;
                case "2": {
                    ConsoleHelper.printHeader("CONFIRMED CUSTOMER BOOKINGS");
                    List<Booking> list = bookingService.getConfirmedBookings();
                    System.out.printf("Displaying %d confirmed booking(s):%n%n", list.size());
                    printBookingTable(list, true);
                    double total = list.stream().mapToDouble(Booking::getTotalAmount).sum();
                    System.out.printf("%nTotal Confirmed Bookings: %d | Total Active Value: Rs. %.2f%n", list.size(), total);
                    pause();
                    break;
                }
                case "3": {
                    ConsoleHelper.printHeader("CANCELLED CUSTOMER BOOKINGS");
                    List<Booking> list = bookingService.getCancelledBookings();
                    System.out.printf("Displaying %d cancelled booking(s):%n%n", list.size());
                    printBookingTable(list, true);
                    double refunds = list.stream().mapToDouble(Booking::getRefundAmount).sum();
                    System.out.printf("%nTotal Cancelled Bookings: %d | Total Refunded Value: Rs. %.2f%n", list.size(), refunds);
                    pause();
                    break;
                }
                case "4": {
                    ConsoleHelper.printHeader("SEARCH BOOKING BY ID");
                    System.out.print("Enter Booking ID (e.g. B1001): ");
                    String id = scanner.nextLine().trim();
                    Booking b = bookingService.getBookingById(id);
                    if (b != null) {
                        System.out.println("\nBooking Details Found:");
                        printBookingTable(List.of(b), true);
                        if ("CANCELLED".equalsIgnoreCase(b.getStatus())) {
                            System.out.printf("  Cancellation Date: %s | Refund Issued: Rs. %.2f%n",
                                    b.getFormattedCancellationDate(), b.getRefundAmount());
                        }
                    } else {
                        ConsoleHelper.printError("No booking found with ID '" + id + "'.");
                    }
                    pause();
                    break;
                }
                case "5": {
                    ConsoleHelper.printHeader("ADMINISTRATIVE BOOKING CANCELLATION");
                    System.out.print("Enter Booking ID to cancel: ");
                    String id = scanner.nextLine().trim();
                    Booking b = bookingService.getBookingById(id);
                    if (b == null) {
                        ConsoleHelper.printError("Booking ID '" + id + "' not found.");
                        pause();
                        break;
                    }
                    if ("CANCELLED".equalsIgnoreCase(b.getStatus())) {
                        ConsoleHelper.printError("Booking '" + id + "' is already CANCELLED.");
                        pause();
                        break;
                    }
                    BigDecimal refund = bookingService.calculateRefund(b);
                    System.out.printf("Booking [%s] for Movie '%s' by Customer '%s'%n",
                            b.getBookingId(), b.getMovieTitle(), b.getCustomerName());
                    System.out.printf("Seats: %s | Amount: Rs. %.2f | Refund: Rs. %.2f%n",
                            b.getSeatsCommaSeparated(), b.getTotalAmount(), refund.doubleValue());
                    System.out.print("Confirm administrative cancellation? (yes/no): ");
                    String confirm = scanner.nextLine().trim();
                    if ("yes".equalsIgnoreCase(confirm) || "y".equalsIgnoreCase(confirm)) {
                        try {
                            Booking cancelled = bookingService.cancelBooking(b.getBookingId(), 0);
                            System.out.println(bookingService.generateCancellationReceipt(cancelled, refund));
                            ConsoleHelper.printSuccess("Booking cancelled by Administrator. Seats released.");
                        } catch (Exception e) {
                            ConsoleHelper.printError("Cancellation failed: " + e.getMessage());
                        }
                    } else {
                        ConsoleHelper.printInfo("Administrative cancellation aborted.");
                    }
                    pause();
                    break;
                }
                case "6":
                    managing = false;
                    break;
                default:
                    ConsoleHelper.printError("Invalid option! Please enter 1 to 6.");
                    pause();
            }
        }
    }

    private void handleAdminReports() {
        boolean reporting = true;
        while (reporting) {
            System.out.println();
            System.out.println("========================================");
            System.out.println("       SALES & REVENUE REPORTS          ");
            System.out.println("========================================");
            System.out.println("1. Executive Sales & Refund KPIs");
            System.out.println("2. Movie-wise Sales & Volume Report");
            System.out.println("3. Show-wise Seat Occupancy Report");
            System.out.println("4. Date-wise Sales & Revenue Report");
            System.out.println("5. Return to Admin Dashboard");
            System.out.println("----------------------------------------");
            System.out.print("Enter your choice (1-5): ");
            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1": {
                    ConsoleHelper.printHeader("EXECUTIVE SALES & REFUND KPIS");
                    SalesReportKPI kpis = reportService.getKPIs();
                    printKPISummaryCard(kpis);
                    pause();
                    break;
                }
                case "2": {
                    ConsoleHelper.printHeader("MOVIE-WISE SALES & VOLUME REPORT");
                    List<MovieSalesReport> reports = reportService.getMovieWiseSalesReport();
                    printMovieSalesReportTable(reports);
                    pause();
                    break;
                }
                case "3": {
                    ConsoleHelper.printHeader("SHOW-WISE SEAT OCCUPANCY REPORT");
                    List<ShowOccupancyReport> reports = reportService.getShowWiseOccupancyReport();
                    printShowOccupancyReportTable(reports);
                    pause();
                    break;
                }
                case "4": {
                    ConsoleHelper.printHeader("DATE-WISE SALES & REVENUE REPORT");
                    System.out.print("Enter Start Date (YYYY-MM-DD): ");
                    LocalDate start = InputValidator.parseDate(scanner.nextLine().trim());
                    if (start == null) {
                        ConsoleHelper.printError("Invalid start date format. Expected YYYY-MM-DD.");
                        pause();
                        break;
                    }
                    System.out.print("Enter End Date (YYYY-MM-DD): ");
                    LocalDate end = InputValidator.parseDate(scanner.nextLine().trim());
                    if (end == null) {
                        ConsoleHelper.printError("Invalid end date format. Expected YYYY-MM-DD.");
                        pause();
                        break;
                    }
                    if (start.isAfter(end)) {
                        ConsoleHelper.printError("Start date cannot be after end date.");
                        pause();
                        break;
                    }
                    List<DailySalesReport> reports = reportService.getDateWiseSalesReport(start, end);
                    printDailySalesReportTable(reports);
                    pause();
                    break;
                }
                case "5":
                    reporting = false;
                    break;
                default:
                    ConsoleHelper.printError("Invalid option! Please enter 1 to 5.");
                    pause();
            }
        }
    }

    private void printKPISummaryCard(SalesReportKPI kpi) {
        System.out.println("========================================================");
        System.out.println("             CINEBOOK REVENUE & SALES KPIs              ");
        System.out.println("========================================================");
        System.out.printf("  Total Bookings Placed  : %d%n", kpi.getTotalBookings());
        System.out.printf("  Active Confirmed       : %d%n", kpi.getTotalConfirmedBookings());
        System.out.printf("  Cancelled Bookings     : %d%n", kpi.getTotalCancelledBookings());
        System.out.println("--------------------------------------------------------");
        System.out.printf("  Gross Booking Value    : Rs. %.2f%n", kpi.getGrossRevenue());
        System.out.printf("  Total Refunds Issued   : Rs. %.2f%n", kpi.getTotalRefunds());
        System.out.println("--------------------------------------------------------");
        System.out.printf("  NET REVENUE GENERATED  : Rs. %.2f%n", kpi.getNetRevenue());
        System.out.println("========================================================");
    }

    private void printMovieSalesReportTable(List<MovieSalesReport> reports) {
        if (reports == null || reports.isEmpty()) {
            System.out.println("\n  [No movie sales data recorded.]\n");
            return;
        }

        System.out.println("+-----+--------------------------------+--------------------+--------------+----------------+");
        System.out.println("| ID  | Movie Title                    | Confirmed Bookings | Tickets Sold | Gross Revenue  |");
        System.out.println("+-----+--------------------------------+--------------------+--------------+----------------+");

        int totalBookings = 0;
        int totalTickets = 0;
        double totalGross = 0.0;

        for (MovieSalesReport r : reports) {
            String title = truncate(r.getTitle(), 30);
            System.out.printf("| %-3d | %-30s |        %-11d |     %-8d | Rs. %-10.2f |%n",
                    r.getMovieId(), title, r.getConfirmedBookingsCount(), r.getTicketsSold(), r.getGrossRevenue());
            totalBookings += r.getConfirmedBookingsCount();
            totalTickets += r.getTicketsSold();
            totalGross += r.getGrossRevenue();
        }
        System.out.println("+-----+--------------------------------+--------------------+--------------+----------------+");
        System.out.printf("| TOTAL                                |        %-11d |     %-8d | Rs. %-10.2f |%n",
                totalBookings, totalTickets, totalGross);
        System.out.println("+-----+--------------------------------+--------------------+--------------+----------------+");
    }

    private void printShowOccupancyReportTable(List<ShowOccupancyReport> reports) {
        if (reports == null || reports.isEmpty()) {
            System.out.println("\n  [No show occupancy data recorded.]\n");
            return;
        }

        System.out.println("+-----+--------------------------------+-------------+----------+--------+----------+----------+-----------+-------------+");
        System.out.println("| ID  | Movie Title                    | Date        | Time     | Screen | Capacity | Reserved | Available | Occupancy % |");
        System.out.println("+-----+--------------------------------+-------------+----------+--------+----------+----------+-----------+-------------+");

        for (ShowOccupancyReport r : reports) {
            String title = truncate(r.getMovieTitle(), 30);
            System.out.printf("| %-3d | %-30s | %-11s | %-8s |   %-4d |     %-4d |     %-4d |      %-4d |   %6.2f %%  |%n",
                    r.getShowId(), title, r.getFormattedDate(), r.getFormattedTime(),
                    r.getScreenNumber(), r.getTotalCapacity(), r.getReservedSeats(), r.getAvailableSeats(), r.getOccupancyPercentage());
        }
        System.out.println("+-----+--------------------------------+-------------+----------+--------+----------+----------+-----------+-------------+");
    }

    private void printDailySalesReportTable(List<DailySalesReport> reports) {
        if (reports == null || reports.isEmpty()) {
            System.out.println("\n  [No sales records found for the selected date range.]\n");
            return;
        }

        System.out.println("+-------------+--------------------+--------------------+---------------+---------------+---------------+");
        System.out.println("| Date        | Confirmed Bookings | Cancelled Bookings | Gross Revenue | Total Refunds | Net Revenue   |");
        System.out.println("+-------------+--------------------+--------------------+---------------+---------------+---------------+");

        int totalConfirmed = 0;
        int totalCancelled = 0;
        double totalGross = 0.0;
        double totalRefunds = 0.0;
        double totalNet = 0.0;

        for (DailySalesReport r : reports) {
            System.out.printf("| %-11s |        %-11d |        %-11d | Rs. %-9.2f | Rs. %-9.2f | Rs. %-9.2f |%n",
                    r.getFormattedDate(), r.getConfirmedBookingsCount(), r.getCancelledBookingsCount(),
                    r.getGrossRevenue(), r.getRefundAmount(), r.getNetRevenue());
            totalConfirmed += r.getConfirmedBookingsCount();
            totalCancelled += r.getCancelledBookingsCount();
            totalGross += r.getGrossRevenue();
            totalRefunds += r.getRefundAmount();
            totalNet += r.getNetRevenue();
        }
        System.out.println("+-------------+--------------------+--------------------+---------------+---------------+---------------+");
        System.out.printf("| TOTAL       |        %-11d |        %-11d | Rs. %-9.2f | Rs. %-9.2f | Rs. %-9.2f |%n",
                totalConfirmed, totalCancelled, totalGross, totalRefunds, totalNet);
        System.out.println("+-------------+--------------------+--------------------+---------------+---------------+---------------+");
    }

    // =========================================================================
    // TABLE PRESENTATION UTILITIES
    // =========================================================================

    private void printMovieTable(List<Movie> movies) {
        if (movies == null || movies.isEmpty()) {
            System.out.println("\n  [No movies found in this view.]\n");
            return;
        }

        System.out.println("+-----+--------------------------------+--------------------+----------+----------+--------+-----------+");
        System.out.println("| ID  | Title                          | Genre              | Duration | Language | Rating | Price     |");
        System.out.println("+-----+--------------------------------+--------------------+----------+----------+--------+-----------+");

        for (Movie m : movies) {
            String title = truncate(m.getTitle(), 30);
            String genre = truncate(m.getGenre(), 18);
            String lang = truncate(m.getLanguage(), 8);
            System.out.printf("| %-3d | %-30s | %-18s | %4d min | %-8s |  %4.1f  | Rs. %-5.2f |%n",
                    m.getMovieId(), title, genre, m.getDuration(), lang, m.getRating(), m.getTicketPrice());
        }
        System.out.println("+-----+--------------------------------+--------------------+----------+----------+--------+-----------+");
    }

    private void printShowTable(List<Show> shows) {
        if (shows == null || shows.isEmpty()) {
            System.out.println("\n  [No scheduled shows found for this selection.]\n");
            return;
        }

        System.out.println("+-----+--------------------------------+-------------+----------+--------+-------+-----------+");
        System.out.println("| ID  | Movie Title                    | Date        | Time     | Screen | Seats | Price     |");
        System.out.println("+-----+--------------------------------+-------------+----------+--------+-------+-----------+");

        for (Show s : shows) {
            String title = truncate(s.getMovieTitle(), 30);
            System.out.printf("| %-3d | %-30s | %-11s | %-8s |   %-4d |  %-4d | Rs. %-5.2f |%n",
                    s.getShowId(), title, s.getFormattedDate(), s.getFormattedTime(),
                    s.getScreenNumber(), s.getTotalSeats(), s.getTicketPrice());
        }
        System.out.println("+-----+--------------------------------+-------------+----------+--------+-------+-----------+");
    }

    private void printBookingTable(List<Booking> bookings, boolean includeCustomer) {
        if (bookings == null || bookings.isEmpty()) {
            System.out.println("\n  [No bookings recorded.]\n");
            return;
        }

        if (includeCustomer) {
            System.out.println("+---------------+----------------------+--------------------+-------------+----------+--------+--------------------+---------+-----------+-----------+-----------+");
            System.out.println("| Booking ID    | Customer             | Movie Title        | Date        | Time     | Screen | Reserved Seats     | Tickets | Total     | Refund    | Status    |");
            System.out.println("+---------------+----------------------+--------------------+-------------+----------+--------+--------------------+---------+-----------+-----------+-----------+");

            for (Booking b : bookings) {
                String cust = truncate(b.getCustomerName(), 20);
                String title = truncate(b.getMovieTitle(), 18);
                String seats = truncate(b.getSeatsCommaSeparated(), 18);
                System.out.printf("| %-13s | %-20s | %-18s | %-11s | %-8s |   %-4d | %-18s |   %-5d | Rs. %-5.2f | Rs. %-5.2f | %-9s |%n",
                        b.getBookingId(), cust, title, b.getFormattedDate(), b.getFormattedTime(),
                        b.getScreenNumber(), seats, b.getSeatNumbers().size(), b.getTotalAmount(), b.getRefundAmount(), b.getStatus());
            }
            System.out.println("+---------------+----------------------+--------------------+-------------+----------+--------+--------------------+---------+-----------+-----------+-----------+");
        } else {
            System.out.println("+---------------+--------------------+-------------+----------+--------+--------------------+---------+-----------+-----------+-----------+");
            System.out.println("| Booking ID    | Movie Title        | Date        | Time     | Screen | Reserved Seats     | Tickets | Total     | Refund    | Status    |");
            System.out.println("+---------------+--------------------+-------------+----------+--------+--------------------+---------+-----------+-----------+-----------+");

            for (Booking b : bookings) {
                String title = truncate(b.getMovieTitle(), 18);
                String seats = truncate(b.getSeatsCommaSeparated(), 18);
                System.out.printf("| %-13s | %-18s | %-11s | %-8s |   %-4d | %-18s |   %-5d | Rs. %-5.2f | Rs. %-5.2f | %-9s |%n",
                        b.getBookingId(), title, b.getFormattedDate(), b.getFormattedTime(),
                        b.getScreenNumber(), seats, b.getSeatNumbers().size(), b.getTotalAmount(), b.getRefundAmount(), b.getStatus());
            }
            System.out.println("+---------------+--------------------+-------------+----------+--------+--------------------+---------+-----------+-----------+-----------+");
        }
    }

    private String truncate(String text, int maxLength) {
        if (text == null) return "";
        if (text.length() <= maxLength) return text;
        return text.substring(0, maxLength - 2) + "..";
    }

    private void pause() {
        System.out.print("\nPress [ENTER] to continue...");
        if (scanner.hasNextLine()) {
            scanner.nextLine();
        }
    }
}
