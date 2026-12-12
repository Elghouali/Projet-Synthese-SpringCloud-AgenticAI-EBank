package ma.enset.synthese.credit.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 *
 * @author Dyae Errahmane ZOUHARI
 */
public record DepositPeriod(Instant start, Instant end) {

    public static final ZoneId ZONE = ZoneId.of("Africa/Casablanca");
    private static final LocalDate FIRST_DAY = LocalDate.of(2000, 1, 1);
    private static final LocalDate LAST_DAY = LocalDate.of(9999, 12, 30);

    public static DepositPeriod of(LocalDate from, LocalDate to) {
        LocalDate first = clamp(from, FIRST_DAY);
        LocalDate last = clamp(to, LAST_DAY);
        if (first.isAfter(last)) {
            throw new IllegalArgumentException("La date de début doit précéder la date de fin");
        }
        return new DepositPeriod(startOf(first), startOf(last.plusDays(1)));
    }

    private static LocalDate clamp(LocalDate date, LocalDate fallback) {
        if (date == null) {
            return fallback;
        }
        if (date.isBefore(FIRST_DAY)) {
            return FIRST_DAY;
        }
        return date.isAfter(LAST_DAY) ? LAST_DAY : date;
    }

    private static Instant startOf(LocalDate date) {
        return date.atStartOfDay(ZONE).toInstant();
    }
}
