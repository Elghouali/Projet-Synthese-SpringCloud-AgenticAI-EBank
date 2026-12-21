package ma.enset.synthese.chatbot.mcp;

/**
 *
 * @author Yousef ELHAID
 */
public class CreditUnavailableException extends RuntimeException {

    public CreditUnavailableException(String reason) {
        super(reason);
    }
}
