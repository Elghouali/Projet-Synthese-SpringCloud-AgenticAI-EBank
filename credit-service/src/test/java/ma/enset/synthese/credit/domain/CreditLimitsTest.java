package ma.enset.synthese.credit.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 *
 * @author Dyae Errahmane ZOUHARI
 */
class CreditLimitsTest {

    private final CreditLimits limits = new CreditLimits(new BigDecimal("1000"), new BigDecimal("1000000"), 6, 360);

    @ParameterizedTest
    @CsvSource({"1000,6", "1000000,360", "50000.55,48", "1000.00,12"})
    void acceptsTheBounds(BigDecimal amount, int months) {
        assertThatCode(() -> limits.check(amount, months)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @CsvSource({"999.99,12", "1000000.01,12", "-5000,12", "5000.001,12", "5000,5", "5000,361", "5000,0", ",12"})
    void rejectsEverythingElse(BigDecimal amount, int months) {
        assertThatThrownBy(() -> limits.check(amount, months)).isInstanceOf(IllegalArgumentException.class);
    }
}
