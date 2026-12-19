package ma.enset.synthese.notification.messaging;

import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 *
 * @author Zakariae ELGHOUALI
 */
@Component
public class CreditEventReader {

    private static final int SUPPORTED_VERSION = 1;

    private final JsonMapper mapper;

    public CreditEventReader(JsonMapper mapper) {
        this.mapper = mapper;
    }

    public CreditEvent read(String payload) {
        CreditEvent event = parse(payload);
        if (event == null || event.version() == null || event.version() != SUPPORTED_VERSION || !event.isComplete()) {
            throw new InvalidEventException("Incomplete or unsupported credit event");
        }
        return event;
    }

    private CreditEvent parse(String payload) {
        try {
            return payload == null ? null : mapper.readValue(payload, CreditEvent.class);
        } catch (JacksonException unreadable) {
            throw new InvalidEventException("Unreadable credit event");
        }
    }
}
