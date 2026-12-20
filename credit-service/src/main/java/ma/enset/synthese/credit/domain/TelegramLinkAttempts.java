package ma.enset.synthese.credit.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;

/**
 *
 * @author Yousef ELHAID
 */
@Entity
@Table(name = "telegram_link_attempts")
public class TelegramLinkAttempts {

    public static final int MAX_FAILURES = 5;
    private static final Duration WINDOW = Duration.ofMinutes(15);

    @Id
    private Long telegramUserId;

    @Column(nullable = false)
    private int failures;

    @Column(nullable = false)
    private Instant windowEndsAt;

    protected TelegramLinkAttempts() {
    }

    public TelegramLinkAttempts(Long telegramUserId, Instant now) {
        this.telegramUserId = telegramUserId;
        this.windowEndsAt = now.plus(WINDOW);
    }

    public boolean isBlocked(Instant now) {
        return failures >= MAX_FAILURES && now.isBefore(windowEndsAt);
    }

    public void recordFailure(Instant now) {
        if (!now.isBefore(windowEndsAt)) {
            failures = 0;
            windowEndsAt = now.plus(WINDOW);
        }
        failures++;
    }
}
