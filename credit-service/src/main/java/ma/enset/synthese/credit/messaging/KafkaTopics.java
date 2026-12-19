package ma.enset.synthese.credit.messaging;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 *
 * @author Zakariae ELGHOUALI
 */
@Configuration
@EnableScheduling
public class KafkaTopics {

    public static final String CREDIT_EVENTS = "ebank.credit.events.v1";
    public static final String DEAD_LETTERS = CREDIT_EVENTS + ".DLT";

    @Bean
    NewTopic creditEvents() {
        return TopicBuilder.name(CREDIT_EVENTS).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic creditDeadLetters() {
        return TopicBuilder.name(DEAD_LETTERS).partitions(1).replicas(1).build();
    }
}
