package ma.enset.synthese.credit.messaging;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import ma.enset.synthese.credit.domain.CreditChannel;
import ma.enset.synthese.credit.domain.CreditRequest;
import ma.enset.synthese.credit.domain.CreditStatus;

/**
 *
 * @author Zakariae ELGHOUALI
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CreditEvent(
    UUID eventId,
    CreditEventType eventType,
    int version,
    Instant occurredAt,
    String reference,
    Long customerId,
    @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal amount,
    int durationMonths,
    CreditChannel channel,
    CreditStatus status,
    String reason,
    Instant decidedAt) {

    private static final int VERSION = 1;

    public static CreditEvent requested(CreditRequest credit) {
        return of(CreditEventType.CREDIT_REQUESTED, credit, credit.getCreatedAt());
    }

    public static CreditEvent decided(CreditRequest credit) {
        return of(CreditEventType.CREDIT_DECIDED, credit, credit.getDecidedAt());
    }

    private static CreditEvent of(CreditEventType type, CreditRequest credit, Instant occurredAt) {
        return new CreditEvent(UUID.randomUUID(), type, VERSION, occurredAt, credit.getReference(),
            credit.getCustomerId(), credit.getAmount(), credit.getDurationMonths(), credit.getChannel(),
            credit.getStatus(), credit.getReason(), credit.getDecidedAt());
    }
}
