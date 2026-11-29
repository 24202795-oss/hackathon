package hackathon;

/**
 * Thrown when a money amount is zero or negative (or otherwise invalid)
 * for any record type: income, expense, budget or savings goal.
 * Business rule: every amount must be greater than RM0.
 */
public class InvalidAmountException extends Exception {

    public InvalidAmountException(String message) {
        super(message);
    }
}
