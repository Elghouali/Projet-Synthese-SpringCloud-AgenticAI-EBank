package ma.enset.synthese.notification.config;

import ma.enset.synthese.notification.messaging.InvalidEventException;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/**
 *
 * @author Zakariae ELGHOUALI
 */
@Configuration
public class KafkaConfig {

    public static final String CREDIT_EVENTS = "ebank.credit.events.v1";
    public static final String DEAD_LETTERS = CREDIT_EVENTS + ".DLT";
    private static final long RETRY_DELAY_MS = 2000;
    private static final int ANY_PARTITION = -1;

    @Bean
    NewTopic creditEvents() {
        return TopicBuilder.name(CREDIT_EVENTS).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic creditDeadLetters() {
        return TopicBuilder.name(DEAD_LETTERS).partitions(1).replicas(1).build();
    }

    @Bean
    DefaultErrorHandler errorHandler(KafkaTemplate<String, String> kafka) {
        DeadLetterPublishingRecoverer deadLetters = new DeadLetterPublishingRecoverer(kafka,
            (message, failure) -> new TopicPartition(DEAD_LETTERS, ANY_PARTITION));
        DefaultErrorHandler handler = new DefaultErrorHandler(deadLetters,
            new FixedBackOff(RETRY_DELAY_MS, FixedBackOff.UNLIMITED_ATTEMPTS));
        handler.addNotRetryableExceptions(InvalidEventException.class, DataIntegrityViolationException.class);
        return handler;
    }
}
