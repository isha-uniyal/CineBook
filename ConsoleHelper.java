package util;

import java.util.Scanner;

/**
 * ConsoleHelper provides robust, beginner-friendly terminal I/O utilities.
 * Handles Scanner pitfalls (e.g. nextInt() newline consumption), input errors,
 * and decorative banners for a polished academic presentation.
 */
public class ConsoleHelper {
    private static final Scanner scanner = new Scanner(System.in);

    private ConsoleHelper() {
    }

    public static void printHeader(String title) {
        System.out.println();
        System.out.println("========================================");
        int totalWidth = 40;
        int padding = (totalWidth - title.length()) / 2;
        String padStr = " ".repeat(Math.max(0, padding));
        System.out.println(padStr + title);
        System.out.println("========================================");
    }

    public static void printSubHeader(String subtitle) {
        System.out.println();
        System.out.println("--- " + subtitle + " ---");
    }

    public static void printDivider() {
        System.out.println("---------------------------------------------------------------------------------------------------");
    }

    public static void printSuccess(String message) {
        System.out.println("[SUCCESS] " + message);
    }

    public static void printError(String message) {
        System.out.println("[ERROR] " + message);
    }

    public static void printWarning(String message) {
        System.out.println("[WARNING] " + message);
    }

    public static void printInfo(String message) {
        System.out.println("[INFO] " + message);
    }

    public static String readString(String prompt) {
        System.out.print(prompt + ": ");
        return scanner.nextLine().trim();
    }

    public static String readNonEmptyString(String prompt) {
        while (true) {
            System.out.print(prompt + ": ");
            String input = scanner.nextLine().trim();
            if (!input.isEmpty()) {
                return input;
            }
            printError("Input cannot be blank. Please try again.");
        }
    }

    public static int readInt(String prompt) {
        while (true) {
            System.out.print(prompt + ": ");
            String input = scanner.nextLine().trim();
            try {
                return Integer.parseInt(input);
            } catch (NumberFormatException e) {
                printError("Invalid number format. Please enter an integer.");
            }
        }
    }

    public static int readPositiveInt(String prompt) {
        while (true) {
            int value = readInt(prompt);
            if (value > 0) {
                return value;
            }
            printError("Value must be a positive integer.");
        }
    }

    public static double readDouble(String prompt) {
        while (true) {
            System.out.print(prompt + ": ");
            String input = scanner.nextLine().trim();
            try {
                return Double.parseDouble(input);
            } catch (NumberFormatException e) {
                printError("Invalid decimal format. Please enter a valid number (e.g. 250.00).");
            }
        }
    }

    public static double readPositiveDouble(String prompt) {
        while (true) {
            double value = readDouble(prompt);
            if (value > 0.0) {
                return value;
            }
            printError("Value must be a positive number.");
        }
    }

    public static void pausePrompt() {
        System.out.print("\nPress [ENTER] to continue...");
        scanner.nextLine();
    }
}
