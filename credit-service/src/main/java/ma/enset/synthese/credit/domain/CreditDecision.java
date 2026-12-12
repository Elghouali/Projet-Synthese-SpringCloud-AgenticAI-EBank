package ma.enset.synthese.credit.domain;

/**
 *
 * @author Dyae Errahmane ZOUHARI
 */
public enum CreditDecision {
    ACCEPTED, REJECTED;

    CreditStatus toStatus() {
        return this == ACCEPTED ? CreditStatus.ACCEPTED : CreditStatus.REJECTED;
    }
}
