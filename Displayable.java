package model;

/**
 * Displayable represents any domain entity capable of providing a formatted
 * textual representation of its core details.
 * 
 * Demonstrates:
 * - Interface definition and contract-based programming.
 * - Polymorphism across disparate model classes (User, Movie, Show, Booking).
 */
public interface Displayable {
    /**
     * Returns a formatted summary string of the entity's core attributes.
     * 
     * @return Formatted details suitable for console or report display.
     */
    String getDisplayDetails();
}
