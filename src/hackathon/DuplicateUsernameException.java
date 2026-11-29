package hackathon;

/**
 * Thrown when registering an account with a username that already exists
 * in users.txt. Usernames must be unique.
 */
public class DuplicateUsernameException extends Exception {

    public DuplicateUsernameException(String message) {
        super(message);
    }
}
