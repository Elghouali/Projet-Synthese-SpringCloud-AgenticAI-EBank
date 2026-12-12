package ma.enset.synthese.credit.domain;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 *
 * @author Dyae Errahmane ZOUHARI
 */
@ConfigurationProperties("app.credit")
public record CreditLimits(BigDecimal minAmount, BigDecimal maxAmount, int minMonths, int maxMonths) {

    public void check(BigDecimal amount, int durationMonths) {
        if (amount == null || amount.compareTo(minAmount) < 0 || amount.compareTo(maxAmount) > 0) {
            throw new IllegalArgumentException("Le montant doit être compris entre " + minAmount.toPlainString()
                + " et " + maxAmount.toPlainString() + " MAD");
        }
        if (amount.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Le montant accepte deux décimales au maximum");
        }
        if (durationMonths < minMonths || durationMonths > maxMonths) {
            throw new IllegalArgumentException("La durée doit être comprise entre " + minMonths
                + " et " + maxMonths + " mois");
        }
    }
}
