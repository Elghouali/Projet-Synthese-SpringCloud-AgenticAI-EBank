package ma.enset.synthese.notification.messaging;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 *
 * @author Zakariae ELGHOUALI
 */
public record CreditEvent(
    UUID eventId,
    String eventType,
    Integer version,
    Instant occurredAt,
    String reference,
    Long customerId,
    BigDecimal amount,
    Integer durationMonths,
    String channel,
    String status,
    String reason,
    Instant decidedAt) {

    public static final String REQUESTED = "CREDIT_REQUESTED";
    public static final String DECIDED = "CREDIT_DECIDED";

    public boolean isDecision() {
        return DECIDED.equals(eventType);
    }

    boolean isComplete() {
        boolean common = eventId != null && occurredAt != null && reference != null && customerId != null
            && amount != null && durationMonths != null && channel != null && status != null;
        boolean decision = isDecision() && reason != null && decidedAt != null;
        return common && (decision || REQUESTED.equals(eventType));
    }
}
