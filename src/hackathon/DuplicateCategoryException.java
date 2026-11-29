package hackathon;

/**
 * Thrown when an admin tries to add an expense category that already
 * exists (or an empty name). Business rule: categories are unique.
 */
public class DuplicateCategoryException extends Exception {

    public DuplicateCategoryException(String message) {
        super(message);
    }
}
