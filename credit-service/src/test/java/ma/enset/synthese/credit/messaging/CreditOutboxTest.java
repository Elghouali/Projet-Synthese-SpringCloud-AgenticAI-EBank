package ma.enset.synthese.credit.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import ma.enset.synthese.credit.domain.AlreadyDecidedException;
import ma.enset.synthese.credit.domain.CreditChannel;
import ma.enset.synthese.credit.domain.CreditDecision;
import ma.enset.synthese.credit.repo.CreditRequestRepository;
import ma.enset.synthese.credit.service.CreditService;
import ma.enset.synthese.credit.service.SubmitCredit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 *
 * @author Zakariae ELGHOUALI
 */
@SpringBootTest(properties = {"spring.cloud.config.enabled=false", "eureka.client.enabled=false",
    "app.events.publisher-enabled=false", "spring.kafka.admin.auto-create=false"})
class CreditOutboxTest {

    @Autowired
    private CreditService service;
    @Autowired
    private CreditRequestRepository credits;
    @Autowired
    private JsonMapper mapper;
    @MockitoSpyBean
    private OutboxRepository events;

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
    private final KafkaAdmin admin = mock(KafkaAdmin.class);
    private OutboxPublisher publisher;

    @BeforeEach
    void reset() {
        credits.deleteAll();
        events.deleteAll();
        publisher = new OutboxPublisher(events, kafka, admin, Clock.systemUTC());
        when(admin.initialize()).thenReturn(true);
        when(kafka.send(any(), any(), any())).thenReturn(CompletableFuture.completedFuture(null));
    }

    @Test
    void depositAndDecisionEachAddOneEvent() {
        String reference = submit();
        service.decide(reference, CreditDecision.REJECTED, "Endettement");

        List<OutboxEvent> waiting = events.findTop100BySentAtIsNullOrderById();
        assertThat(waiting).hasSize(2).allMatch(event -> event.getReference().equals(reference));
        JsonNode requested = mapper.readTree(waiting.getFirst().getPayload());
        JsonNode decided = mapper.readTree(waiting.getLast().getPayload());
        assertThat(requested.get("eventType").asString()).isEqualTo("CREDIT_REQUESTED");
        assertThat(requested.get("amount").isString()).isTrue();
        assertThat(requested.get("amount").asString()).isEqualTo("50000.00");
        assertThat(requested.get("status").asString()).isEqualTo("PENDING");
        assertThat(requested.has("reason")).isFalse();
        assertThat(decided.get("eventType").asString()).isEqualTo("CREDIT_DECIDED");
        assertThat(decided.get("status").asString()).isEqualTo("REJECTED");
        assertThat(decided.get("reason").asString()).isEqualTo("Endettement");
        assertThat(decided.get("decidedAt").asString()).endsWith("Z");
        assertThat(decided.get("eventId").asString()).isNotEqualTo(requested.get("eventId").asString());
    }

    @Test
    void replayAndRefusedDecisionAddNothing() {
        SubmitCredit command = command();
        String reference = service.submit(command).getReference();
        service.submit(command);
        service.decide(reference, CreditDecision.ACCEPTED, "Accord");

        assertThatThrownBy(() -> service.decide(reference, CreditDecision.REJECTED, "Refus"))
            .isInstanceOf(AlreadyDecidedException.class);
        assertThat(events.count()).isEqualTo(2);
    }

    @Test
    void requestIsRolledBackWhenItsEventCannotBeStored() {
        doThrow(new IllegalStateException("outbox")).when(events).save(any());

        assertThatThrownBy(this::submit).isInstanceOf(IllegalStateException.class);
        assertThat(credits.count()).isZero();
    }

    @Test
    void eventsAreSentInOrderWithTheReferenceAsKeyAndOnlyOnce() {
        String reference = submit();
        service.decide(reference, CreditDecision.ACCEPTED, "Accord");
        List<OutboxEvent> waiting = events.findTop100BySentAtIsNullOrderById();

        publisher.publishWaitingEvents();
        publisher.publishWaitingEvents();

        InOrder order = inOrder(kafka);
        order.verify(kafka).send(KafkaTopics.CREDIT_EVENTS, reference, waiting.getFirst().getPayload());
        order.verify(kafka).send(KafkaTopics.CREDIT_EVENTS, reference, waiting.getLast().getPayload());
        verify(kafka, times(2)).send(any(), any(), any());
        assertThat(events.findTop100BySentAtIsNullOrderById()).isEmpty();
    }

    @Test
    void failureKeepsTheEventAndStopsTheFollowingOnes() {
        String reference = submit();
        service.decide(reference, CreditDecision.ACCEPTED, "Accord");
        when(kafka.send(any(), any(), any()))
            .thenReturn(CompletableFuture.failedFuture(new KafkaException("down")))
            .thenThrow(new KafkaException("still down"))
            .thenReturn(CompletableFuture.completedFuture(null));

        publisher.publishWaitingEvents();
        publisher.publishWaitingEvents();
        assertThat(events.findTop100BySentAtIsNullOrderById()).hasSize(2);

        publisher.publishWaitingEvents();
        assertThat(events.findTop100BySentAtIsNullOrderById()).isEmpty();
        verify(kafka, times(4)).send(eq(KafkaTopics.CREDIT_EVENTS), eq(reference), any());
    }

    @Test
    void crashBetweenSendAndMarkSendsTheSameEventAgain() {
        submit();
        String payload = events.findTop100BySentAtIsNullOrderById().getFirst().getPayload();
        doThrow(new IllegalStateException("crash")).when(events).save(any());

        assertThatThrownBy(publisher::publishWaitingEvents).isInstanceOf(IllegalStateException.class);
        Mockito.reset(events);
        publisher.publishWaitingEvents();

        verify(kafka, times(2)).send(any(), any(), eq(payload));
        assertThat(events.findTop100BySentAtIsNullOrderById()).isEmpty();
    }

    @Test
    void nothingIsSentBeforeTheTopicsExist() {
        submit();
        when(admin.initialize())
            .thenReturn(false)
            .thenThrow(new IllegalStateException("broker down"))
            .thenReturn(true);

        publisher.publishWaitingEvents();
        publisher.publishWaitingEvents();
        verify(kafka, times(0)).send(any(), any(), any());

        publisher.publishWaitingEvents();
        assertThat(events.findTop100BySentAtIsNullOrderById()).isEmpty();
    }

    private String submit() {
        return service.submit(command()).getReference();
    }

    private static SubmitCredit command() {
        return new SubmitCredit(1L, new BigDecimal("50000"), 48, CreditChannel.ANGULAR, UUID.randomUUID().toString());
    }
}
