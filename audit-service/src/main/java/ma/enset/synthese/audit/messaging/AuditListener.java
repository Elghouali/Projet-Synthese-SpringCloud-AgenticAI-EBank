package ma.enset.synthese.audit.messaging;

import ma.enset.synthese.audit.config.KafkaConfig;
import ma.enset.synthese.audit.service.AuditService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 *
 * @author Zakariae ELGHOUALI
 */
@Component
public class AuditListener {

    private final CreditEventReader reader;
    private final AuditService audit;

    public AuditListener(CreditEventReader reader, AuditService audit) {
        this.reader = reader;
        this.audit = audit;
    }

    @KafkaListener(topics = KafkaConfig.CREDIT_EVENTS)
    void onCreditEvent(String payload) {
        audit.record(reader.read(payload));
    }
}
