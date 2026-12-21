package ma.enset.synthese.chatbot.telegram;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 *
 * @author Yousef ELHAID
 */
public record Draft(UUID id, BigDecimal amount, Integer durationMonths, Instant expiresAt, String reference) {

    public boolean isComplete() {
        return amount != null && durationMonths != null;
    }

    public boolean isSubmitted() {
        return reference != null;
    }

    Draft submittedAs(String creditReference) {
        return new Draft(id, amount, durationMonths, expiresAt, creditReference);
    }
}
