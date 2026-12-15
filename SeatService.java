package service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * SeatService manages theatre seat layout generation, 2D seat matrix rendering,
 * seat label formatting, and customer seat selection validation.
 * 
 * Demonstrates:
 * - Two-dimensional Arrays (String[][] matrix).
 * - Algorithmic layout adaptation to variable show capacities.
 * - HashSet for O(1) duplicate detection and seat availability lookups.
 * - Regular Expressions and defensive input validation.
 */
public class SeatService {
    public static final int COLS_PER_ROW = 5;
    private static final Pattern SEAT_PATTERN = Pattern.compile("^[A-Za-z][1-9][0-9]?$");

    /**
     * Calculates the number of rows required for a given total seat capacity.
     * Uses ceiling division: (totalSeats + COLS_PER_ROW - 1) / COLS_PER_ROW.
     * 
     * @param totalSeats Total seat capacity of the show
     * @return Number of horizontal rows (e.g. 20 seats -> 4 rows, 22 seats -> 5 rows)
     */
    public static int calculateRowCount(int totalSeats) {
        if (totalSeats <= 0) return 0;
        return (totalSeats + COLS_PER_ROW - 1) / COLS_PER_ROW;
    }

    /**
     * Converts a 0-based row index to its corresponding row letter ('A', 'B', 'C', ...).
     * 
     * @param rowIndex 0-based row index
     * @return Character representing the row ('A' for 0, 'B' for 1, etc.)
     */
    public static char getRowLetter(int rowIndex) {
        return (char) ('A' + rowIndex);
    }

    /**
     * Constructs a standard seat code from 0-based row and column indices.
     * Example: rowIndex 0, colIndex 0 -> "A1".
     * 
     * @param rowIndex 0-based row index
     * @param colIndex 0-based column index
     * @return Formatted seat identifier (e.g. "A1", "C4")
     */
    public static String formatSeatCode(int rowIndex, int colIndex) {
        return "" + getRowLetter(rowIndex) + (colIndex + 1);
    }

    /**
     * Builds a two-dimensional String array representing the theatre seat matrix.
     * Each valid seat position contains its label (e.g. "A1").
     * If the show capacity is not an exact multiple of 5, unused slots in the final row contain null.
     * 
     * @param totalSeats Total seat capacity
     * @return 2D String array of dimensions [numRows][COLS_PER_ROW]
     */
    public String[][] buildSeatMatrix(int totalSeats) {
        if (totalSeats <= 0) {
            return new String[0][0];
        }

        int numRows = calculateRowCount(totalSeats);
        String[][] matrix = new String[numRows][COLS_PER_ROW];

        int seatCount = 0;
        for (int r = 0; r < numRows; r++) {
            for (int c = 0; c < COLS_PER_ROW; c++) {
                if (seatCount < totalSeats) {
                    matrix[r][c] = formatSeatCode(r, c);
                    seatCount++;
                } else {
                    matrix[r][c] = null; // Unused slot in non-multiple capacities
                }
            }
        }
        return matrix;
    }

    /**
     * Generates an ordered list of all valid seat codes for a given capacity.
     * 
     * @param totalSeats Total show seat capacity
     * @return List of valid seat identifiers (e.g. ["A1", "A2", ..., "D5"])
     */
    public List<String> getAllValidSeatCodes(int totalSeats) {
        List<String> list = new ArrayList<>();
        if (totalSeats <= 0) return list;

        int numRows = calculateRowCount(totalSeats);
        int count = 0;
        for (int r = 0; r < numRows; r++) {
            for (int c = 0; c < COLS_PER_ROW; c++) {
                if (count < totalSeats) {
                    list.add(formatSeatCode(r, c));
                    count++;
                }
            }
        }
        return list;
    }

    /**
     * Validates whether a seat code belongs to the valid seat layout of a show.
     * 
     * @param seatCode Candidate seat identifier (e.g. "A1", "c3")
     * @param totalSeats Show capacity
     * @return true if valid and within bounds, false otherwise
     */
    public boolean isValidSeatCode(String seatCode, int totalSeats) {
        if (seatCode == null || totalSeats <= 0) return false;
        String clean = seatCode.trim().toUpperCase();
        if (!SEAT_PATTERN.matcher(clean).matches()) return false;

        char rowChar = clean.charAt(0);
        int colNum;
        try {
            colNum = Integer.parseInt(clean.substring(1));
        } catch (NumberFormatException e) {
            return false;
        }

        int rowIndex = rowChar - 'A';
        int colIndex = colNum - 1;

        if (rowIndex < 0 || colIndex < 0 || colIndex >= COLS_PER_ROW) {
            return false;
        }

        int linearIndex = (rowIndex * COLS_PER_ROW) + colIndex;
        return linearIndex < totalSeats;
    }

    /**
     * Renders the 2D theatre layout to the console.
     * Displays a screen banner, column numbers, row letters, and seat indicators:
     * - [A1] = Available
     * - [XX] = Booked / Reserved
     * 
     * @param totalSeats Total show capacity
     * @param bookedSeats Set of already-booked seat numbers retrieved from the database
     */
    public void displaySeatLayout(int totalSeats, Set<String> bookedSeats) {
        if (totalSeats <= 0) {
            System.out.println("  [Invalid seating capacity]");
            return;
        }

        Set<String> reserved = (bookedSeats != null) ? bookedSeats : new HashSet<>();
        String[][] matrix = buildSeatMatrix(totalSeats);
        int numRows = matrix.length;

        System.out.println();
        System.out.println("        +----------------------------------------+");
        System.out.println("        |            SCREEN THIS WAY             |");
        System.out.println("        +----------------------------------------+");
        System.out.println();

        // Print column headers
        System.out.print("           ");
        for (int c = 1; c <= COLS_PER_ROW; c++) {
            System.out.printf("  %d    ", c);
        }
        System.out.println();
        System.out.println("        ------------------------------------------");

        int bookedCount = 0;

        // Print each row
        for (int r = 0; r < numRows; r++) {
            char rowLetter = getRowLetter(r);
            System.out.printf("     %c  | ", rowLetter);

            for (int c = 0; c < COLS_PER_ROW; c++) {
                String seatCode = matrix[r][c];
                if (seatCode == null) {
                    // Empty space for non-rectangular final row
                    System.out.print("       ");
                } else if (reserved.contains(seatCode)) {
                    // Booked seat
                    System.out.print(" [XX]  ");
                    bookedCount++;
                } else {
                    // Available seat
                    System.out.printf(" [%-2s] ", seatCode);
                }
            }
            System.out.println();
        }

        System.out.println("        ------------------------------------------");
        int availableCount = totalSeats - bookedCount;
        System.out.printf("        Legend: [SeatID] = Available   [XX] = Booked%n");
        System.out.printf("        Total Seats: %d | Available: %d | Booked: %d%n%n",
                totalSeats, availableCount, bookedCount);
    }

    /**
     * Parses and validates a comma-separated string of seat identifiers.
     * Enforces:
     * - Non-empty selection.
     * - Syntactic format validity (e.g. "A1").
     * - Range verification against total show capacity.
     * - Availability check against MySQL reserved seats.
     * - Duplicate detection within the selection request.
     * 
     * @param seatInput Raw user input (e.g. "A1, A2, B3")
     * @param totalSeats Total seats in the show
     * @param bookedSeats Current reserved seats from MySQL
     * @return List of validated, uppercase seat codes
     * @throws IllegalArgumentException on any validation failure with descriptive explanation
     */
    public List<String> parseAndValidateSeats(String seatInput, int totalSeats, Set<String> bookedSeats) {
        if (seatInput == null || seatInput.trim().isEmpty()) {
            throw new IllegalArgumentException("Seat selection cannot be blank. Please select at least one seat.");
        }

        String[] tokens = seatInput.split(",");
        List<String> selectedSeats = new ArrayList<>();
        Set<String> duplicateCheck = new HashSet<>();
        Set<String> reserved = (bookedSeats != null) ? bookedSeats : new HashSet<>();

        for (String token : tokens) {
            String seat = token.trim().toUpperCase();
            if (seat.isEmpty()) {
                throw new IllegalArgumentException("Invalid input: Empty seat token found between commas.");
            }

            // 1. Format and show capacity boundary check
            if (!isValidSeatCode(seat, totalSeats)) {
                throw new IllegalArgumentException("Seat '" + seat +
                        "' is invalid or out of range for this theatre screen (Capacity: " + totalSeats + " seats).");
            }

            // 2. Duplicate selection check within the current request
            if (!duplicateCheck.add(seat)) {
                throw new IllegalArgumentException("Duplicate seat selected in your request: '" + seat +
                        "'. Each seat can only be selected once.");
            }

            // 3. Availability check against database
            if (reserved.contains(seat)) {
                throw new IllegalArgumentException("Seat '" + seat +
                        "' is already booked. Please choose an available seat.");
            }

            selectedSeats.add(seat);
        }

        if (selectedSeats.isEmpty()) {
            throw new IllegalArgumentException("No valid seats were selected.");
        }

        return selectedSeats;
    }
}
