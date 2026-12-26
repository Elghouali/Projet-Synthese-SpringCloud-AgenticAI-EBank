package ma.enset.synthese.notification.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import ma.enset.synthese.notification.config.KafkaConfig;
import ma.enset.synthese.notification.repo.NotificationRepository;
import ma.enset.synthese.notification.service.NotificationService;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/**
 *
 * @author Zakariae ELGHOUALI
 */
@EmbeddedKafka(partitions = 1, bootstrapServersProperty = "spring.kafka.bootstrap-servers")
@SpringBootTest(properties = {"spring.cloud.config.enabled=false", "eureka.client.enabled=false"})
class CreditEventConsumerTest {

    private static final String KEY = "CR-2026-TEST";

    @Autowired
    private KafkaTemplate<String, String> kafka;
    @Autowired
    private EmbeddedKafkaBroker broker;
    @Autowired
    private NotificationRepository stored;
    @MockitoSpyBean
    private NotificationService service;

    @BeforeEach
    void reset() {
        stored.deleteAll();
    }

    @Test
    void onlyDecisionsNotifyTheClient() throws Exception {
        send(request(UUID.randomUUID()));
        send(decision(UUID.randomUUID()));

        awaitCount(1);
        assertThat(service.latest(1L)).singleElement().satisfies(notification -> {
            assertThat(notification.getStatus()).isEqualTo("ACCEPTED");
            assertThat(notification.getReason()).isEqualTo("Dossier complet");
            assertThat(notification.isRead()).isFalse();
        });
        assertThat(service.latest(2L)).isEmpty();
    }

    @Test
    void unreadNotificationsComeFirst() throws Exception {
        send(decision(UUID.randomUUID()));
        send(decision(UUID.randomUUID()));
        awaitCount(2);
        Long newest = service.latest(1L).getFirst().getId();

        service.markRead(newest, 1L);

        assertThat(service.latest(1L)).last().satisfies(last -> assertThat(last.getId()).isEqualTo(newest));
        assertThat(service.unread(1L)).isOne();
    }

    @Test
    void replayedEventIsStoredOnce() throws Exception {
        String decision = decision(UUID.randomUUID());
        send(decision);
        send(decision);
        send(decision);
        String last = decision(UUID.randomUUID());
        send(last);

        awaitCount(2);
        assertThat(stored.count()).isEqualTo(2);
    }

    @Test
    void brokenMessagesGoToTheDeadLetterTopicWithoutBlocking() throws Exception {
        String notJson = "not json " + UUID.randomUUID();
        String incomplete = "{\"eventId\":\"" + UUID.randomUUID() + "\",\"eventType\":\"CREDIT_DECIDED\",\"version\":1}";
        String tooLong = decision(UUID.randomUUID()).replace(KEY, "X".repeat(40));
        send(notJson);
        send(incomplete);
        send(tooLong);
        send(decision(UUID.randomUUID()));

        awaitCount(1);
        Map<String, Object> properties = KafkaTestUtils.consumerProps(broker, "dead-letters-" + UUID.randomUUID(), false);
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        try (Consumer<String, String> consumer = new DefaultKafkaConsumerFactory<String, String>(properties,
            new StringDeserializer(),
            new StringDeserializer()).createConsumer()) {
            consumer.subscribe(List.of(KafkaConfig.DEAD_LETTERS));
            assertThat(KafkaTestUtils.getRecords(consumer, Duration.ofSeconds(10), 3))
                .extracting(ConsumerRecord::value).contains(notJson, incomplete, tooLong);
        }
    }

    @Test
    void temporaryFailureIsRetriedUntilTheEventIsStored() throws Exception {
        doThrow(new QueryTimeoutException("database down")).doCallRealMethod().when(service).notifyDecision(any());

        send(decision(UUID.randomUUID()));

        awaitCount(1);
    }

    private void awaitCount(long expected) {
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(stored.count()).isEqualTo(expected));
    }

    private void send(String payload) throws Exception {
        kafka.send(KafkaConfig.CREDIT_EVENTS, KEY, payload).get(10, TimeUnit.SECONDS);
    }

    private static String decision(UUID eventId) {
        return """
            {"eventId":"%s","eventType":"CREDIT_DECIDED","version":1,"occurredAt":"2026-07-14T12:00:00Z",
             "reference":"CR-2026-TEST","customerId":1,"amount":"50000.00","durationMonths":48,"channel":"TELEGRAM",
             "status":"ACCEPTED","reason":"Dossier complet","decidedAt":"2026-07-14T12:00:00Z","futureField":true}
            """.formatted(eventId);
    }

    private static String request(UUID eventId) {
        return """
            {"eventId":"%s","eventType":"CREDIT_REQUESTED","version":1,"occurredAt":"2026-07-14T11:00:00Z",
             "reference":"CR-2026-TEST","customerId":1,"amount":"50000.00","durationMonths":48,"channel":"TELEGRAM",
             "status":"PENDING"}
            """.formatted(eventId);
    }
}
