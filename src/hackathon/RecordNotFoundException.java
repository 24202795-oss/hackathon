package hackathon;

/**
 * Thrown when an update, delete or search targets a record that does not
 * exist within the current user's own records.
 */
public class RecordNotFoundException extends Exception {

    public RecordNotFoundException(String message) {
        super(message);
    }
}
