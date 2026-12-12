package ma.enset.synthese.credit.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/**
 *
 * @author Dyae Errahmane ZOUHARI
 */
class CreditRequestTest {

    private static final Instant DEPOSIT = Instant.parse("2026-03-01T10:00:00Z");
    private static final Instant DECISION = Instant.parse("2026-03-02T10:00:00Z");

    private final CreditRequest credit = new CreditRequest("CR-2026-TEST", 1L, new BigDecimal("50000"), 48,
        CreditChannel.ANGULAR, "test-key-0000000001", DEPOSIT);

    @Test
    void newRequestIsPendingWithTwoDecimals() {
        assertThat(credit.getStatus()).isEqualTo(CreditStatus.PENDING);
        assertThat(credit.getAmount().toPlainString()).isEqualTo("50000.00");
        assertThat(credit.getReason()).isNull();
        assertThat(credit.getDecidedAt()).isNull();
    }

    @Test
    void decisionStoresStatusReasonAndDate() {
        credit.decide(CreditDecision.ACCEPTED, "  Revenus suffisants ", DECISION);

        assertThat(credit.getStatus()).isEqualTo(CreditStatus.ACCEPTED);
        assertThat(credit.getReason()).isEqualTo("Revenus suffisants");
        assertThat(credit.getDecidedAt()).isEqualTo(DECISION);
    }

    @Test
    void firstDecisionNeverChanges() {
        credit.decide(CreditDecision.REJECTED, "Endettement trop élevé", DECISION);

        assertThatThrownBy(() -> credit.decide(CreditDecision.ACCEPTED, "Autre avis", DECISION.plusSeconds(1)))
            .isInstanceOf(AlreadyDecidedException.class);
        assertThat(credit.getStatus()).isEqualTo(CreditStatus.REJECTED);
        assertThat(credit.getReason()).isEqualTo("Endettement trop élevé");
        assertThat(credit.getDecidedAt()).isEqualTo(DECISION);
    }

    @Test
    void reasonIsMandatoryForBothDecisions() {
        for (CreditDecision decision : CreditDecision.values()) {
            for (String reason : new String[] {null, "", "   ", "x".repeat(501)}) {
                assertThatThrownBy(() -> credit.decide(decision, reason, DECISION))
                    .isInstanceOf(IllegalArgumentException.class);
            }
        }
        assertThat(credit.getStatus()).isEqualTo(CreditStatus.PENDING);
    }
}
