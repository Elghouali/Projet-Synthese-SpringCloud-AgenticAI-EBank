package ma.enset.synthese.credit.messaging;

import java.time.Clock;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 *
 * @author Zakariae ELGHOUALI
 */
@Component
@ConditionalOnProperty(name = "app.events.publisher-enabled", matchIfMissing = true)
public class OutboxPublisher {

    private static final Logger LOG = LoggerFactory.getLogger(OutboxPublisher.class);
    private static final long ACKNOWLEDGEMENT_SECONDS = 15;

    private final OutboxRepository events;
    private final KafkaTemplate<String, String> kafka;
    private final KafkaAdmin admin;
    private final Clock clock;
    private boolean topicsReady;

    public OutboxPublisher(OutboxRepository events, KafkaTemplate<String, String> kafka, KafkaAdmin admin, Clock clock) {
        this.events = events;
        this.kafka = kafka;
        this.admin = admin;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.events.publish-delay:1s}")
    public void publishWaitingEvents() {
        for (OutboxEvent event : events.findTop100BySentAtIsNullOrderById()) {
            if (!publish(event)) {
                return;
            }
        }
    }

    private boolean publish(OutboxEvent event) {
        try {
            if (!topicsReady) {
                topicsReady = admin.initialize();
            }
            if (!topicsReady) {
                return false;
            }
            kafka.send(KafkaTopics.CREDIT_EVENTS, event.getReference(), event.getPayload())
                .get(ACKNOWLEDGEMENT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return false;
        } catch (ExecutionException | TimeoutException | KafkaException | IllegalStateException failure) {
            topicsReady = false;
            LOG.warn("Kafka unavailable, event {} stays in the outbox ({})", event.getEventId(),
                failure.getClass().getSimpleName());
            return false;
        }
        event.markSent(clock.instant());
        events.save(event);
        return true;
    }
}
