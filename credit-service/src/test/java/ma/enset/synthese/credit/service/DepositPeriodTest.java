package ma.enset.synthese.credit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/**
 *
 * @author Dyae Errahmane ZOUHARI
 */
class DepositPeriodTest {

    private static final LocalDate DAY = LocalDate.of(2026, 7, 14);

    @Test
    void oneDayCoversTheWholeCasablancaDay() {
        DepositPeriod period = DepositPeriod.of(DAY, DAY);

        assertThat(period.start()).isEqualTo(DAY.atStartOfDay(DepositPeriod.ZONE).toInstant());
        assertThat(Duration.between(period.start(), period.end())).isEqualTo(Duration.ofDays(1));
    }

    @Test
    void missingBoundsAreOpen() {
        DepositPeriod period = DepositPeriod.of(null, null);

        assertThat(period.start()).isBefore(DAY.atStartOfDay(DepositPeriod.ZONE).toInstant());
        assertThat(period.end()).isAfter(DAY.atStartOfDay(DepositPeriod.ZONE).toInstant());
    }

    @Test
    void extremeDatesAreClamped() {
        DepositPeriod period = DepositPeriod.of(LocalDate.MIN, LocalDate.MAX);

        assertThat(period).isEqualTo(DepositPeriod.of(null, null));
    }

    @Test
    void reversedPeriodIsRejected() {
        assertThatThrownBy(() -> DepositPeriod.of(DAY, DAY.minusDays(1)))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
