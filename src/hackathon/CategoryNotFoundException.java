package hackathon;

/**
 * Thrown when an expense references a category that does not exist.
 * Business rule: expenses can only use categories created by an admin.
 */
public class CategoryNotFoundException extends Exception {

    public CategoryNotFoundException(String message) {
        super(message);
    }
}
