package ma.enset.synthese.chatbot.telegram;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 *
 * @author Yousef ELHAID
 */
public record Draft(UUID id, BigDecimal amount, Integer durationMonths, Instant expiresAt, boolean sent,
                    String reference) {

    public boolean isComplete() {
        return amount != null && durationMonths != null;
    }

    public boolean isSubmitted() {
        return reference != null;
    }

    public boolean isUncertain() {
        return sent && reference == null;
    }

    boolean isAlive(Instant now) {
        return isUncertain() || now.isBefore(expiresAt);
    }

    Draft asSent() {
        return new Draft(id, amount, durationMonths, expiresAt, true, null);
    }

    Draft submittedAs(String creditReference) {
        return new Draft(id, amount, durationMonths, expiresAt, true, creditReference);
    }
}
