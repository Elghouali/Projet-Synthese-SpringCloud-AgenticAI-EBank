package ma.enset.synthese.credit.api;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.time.Instant;
import ma.enset.synthese.credit.domain.CreditChannel;
import ma.enset.synthese.credit.domain.CreditRequest;
import ma.enset.synthese.credit.domain.CreditStatus;

/**
 *
 * @author Dyae Errahmane ZOUHARI
 */
public record CreditView(
    String reference,
    Long customerId,
    @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal amount,
    int durationMonths,
    CreditChannel channel,
    CreditStatus status,
    Instant createdAt,
    String reason,
    Instant decidedAt) {

    static CreditView from(CreditRequest credit) {
        return new CreditView(credit.getReference(), credit.getCustomerId(), credit.getAmount(),
            credit.getDurationMonths(), credit.getChannel(), credit.getStatus(), credit.getCreatedAt(),
            credit.getReason(), credit.getDecidedAt());
    }
}
