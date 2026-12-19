package ma.enset.synthese.audit.messaging;

/**
 *
 * @author Zakariae ELGHOUALI
 */
public class InvalidEventException extends RuntimeException {

    public InvalidEventException(String message) {
        super(message);
    }
}
