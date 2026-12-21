package ma.enset.synthese.chatbot.telegram;

/**
 *
 * @author Yousef ELHAID
 */
public class TelegramUnavailableException extends RuntimeException {

    public TelegramUnavailableException(String reason) {
        super(reason);
    }
}
