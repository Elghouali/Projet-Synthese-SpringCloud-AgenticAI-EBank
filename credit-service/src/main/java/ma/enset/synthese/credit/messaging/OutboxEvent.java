package ma.enset.synthese.credit.messaging;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 *
 * @author Zakariae ELGHOUALI
 */
@Entity
@Table(name = "credit_outbox")
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false, length = 36)
    private String eventId;

    @Column(nullable = false, updatable = false, length = 32)
    private String reference;

    @Column(nullable = false, updatable = false, length = 8000)
    private String payload;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant sentAt;

    protected OutboxEvent() {
    }

    public OutboxEvent(String eventId, String reference, String payload, Instant createdAt) {
        this.eventId = eventId;
        this.reference = reference;
        this.payload = payload;
        this.createdAt = createdAt;
    }

    public void markSent(Instant at) {
        this.sentAt = at;
    }

    public Long getId() {
        return id;
    }

    public String getEventId() {
        return eventId;
    }

    public String getReference() {
        return reference;
    }

    public String getPayload() {
        return payload;
    }

    public Instant getSentAt() {
        return sentAt;
    }
}
