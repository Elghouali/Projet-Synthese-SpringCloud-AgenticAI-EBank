package ma.enset.synthese.credit.messaging;

import java.time.Clock;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 *
 * @author Zakariae ELGHOUALI
 */
@Component
public class CreditOutbox {

    private final OutboxRepository events;
    private final JsonMapper mapper;
    private final Clock clock;

    public CreditOutbox(OutboxRepository events, JsonMapper mapper, Clock clock) {
        this.events = events;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void add(CreditEvent event) {
        events.save(new OutboxEvent(event.eventId().toString(), event.reference(),
            mapper.writeValueAsString(event), clock.instant()));
    }
}
