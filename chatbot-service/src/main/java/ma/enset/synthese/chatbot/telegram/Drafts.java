package ma.enset.synthese.chatbot.telegram;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 *
 * @author Yousef ELHAID
 */
@Component
public class Drafts {

    static final Duration LIFETIME = Duration.ofMinutes(10);

    private final Map<Long, Draft> drafts = new ConcurrentHashMap<>();
    private final Clock clock;

    public Drafts() {
        this(Clock.systemUTC());
    }

    Drafts(Clock clock) {
        this.clock = clock;
    }

    public Draft start(long telegramUserId) {
        return store(telegramUserId, null, null);
    }

    public Draft complete(long telegramUserId, BigDecimal amount, Integer durationMonths) {
        Draft current = find(telegramUserId).filter(draft -> !draft.isSubmitted()).orElse(null);
        return store(telegramUserId,
            amount != null || current == null ? amount : current.amount(),
            durationMonths != null || current == null ? durationMonths : current.durationMonths());
    }

    public Optional<Draft> find(long telegramUserId) {
        Instant now = clock.instant();
        return Optional.ofNullable(drafts.get(telegramUserId)).filter(draft -> draft.isAlive(now));
    }

    public void markSent(long telegramUserId, Draft draft) {
        drafts.put(telegramUserId, draft.asSent());
    }

    public void markSubmitted(long telegramUserId, Draft draft, String reference) {
        drafts.put(telegramUserId, draft.submittedAs(reference));
    }

    public void remove(long telegramUserId) {
        drafts.remove(telegramUserId);
    }

    private Draft store(long telegramUserId, BigDecimal amount, Integer durationMonths) {
        Instant now = clock.instant();
        drafts.values().removeIf(draft -> !draft.isAlive(now));
        Draft draft = new Draft(UUID.randomUUID(), amount, durationMonths, now.plus(LIFETIME), false, null);
        drafts.put(telegramUserId, draft);
        return draft;
    }
}
