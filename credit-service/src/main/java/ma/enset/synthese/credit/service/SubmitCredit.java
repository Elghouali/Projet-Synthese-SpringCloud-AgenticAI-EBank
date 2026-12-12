package ma.enset.synthese.credit.service;

import java.math.BigDecimal;
import ma.enset.synthese.credit.domain.CreditChannel;

/**
 *
 * @author Dyae Errahmane ZOUHARI
 */
public record SubmitCredit(Long customerId, BigDecimal amount, int durationMonths, CreditChannel channel,
                           String idempotencyKey) {
}
