package ma.enset.synthese.audit.service;

import java.time.Clock;
import java.util.List;
import ma.enset.synthese.audit.domain.AuditEntry;
import ma.enset.synthese.audit.messaging.CreditEvent;
import ma.enset.synthese.audit.repo.AuditRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 *
 * @author Zakariae ELGHOUALI
 */
@Service
public class AuditService {

    private final AuditRepository entries;
    private final Clock clock;

    public AuditService(AuditRepository entries, Clock clock) {
        this.entries = entries;
        this.clock = clock;
    }

    public void record(CreditEvent event) {
        String eventId = event.eventId().toString();
        if (entries.existsByEventId(eventId)) {
            return;
        }
        try {
            entries.saveAndFlush(new AuditEntry(event, clock.instant()));
        } catch (DataIntegrityViolationException conflict) {
            if (!entries.existsByEventId(eventId)) {
                throw conflict;
            }
        }
    }

    public List<AuditEntry> history(String reference) {
        return entries.findByReferenceOrderByOccurredAtAscIdAsc(reference);
    }
}
