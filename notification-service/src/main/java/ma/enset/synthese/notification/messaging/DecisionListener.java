package ma.enset.synthese.notification.messaging;

import ma.enset.synthese.notification.config.KafkaConfig;
import ma.enset.synthese.notification.service.NotificationService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 *
 * @author Zakariae ELGHOUALI
 */
@Component
public class DecisionListener {

    private final CreditEventReader reader;
    private final NotificationService notifications;

    public DecisionListener(CreditEventReader reader, NotificationService notifications) {
        this.reader = reader;
        this.notifications = notifications;
    }

    @KafkaListener(topics = KafkaConfig.CREDIT_EVENTS)
    void onCreditEvent(String payload) {
        CreditEvent event = reader.read(payload);
        if (event.isDecision()) {
            notifications.notifyDecision(event);
        }
    }
}
