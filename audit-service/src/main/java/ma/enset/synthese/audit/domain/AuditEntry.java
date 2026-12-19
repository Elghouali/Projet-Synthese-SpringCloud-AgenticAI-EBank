package ma.enset.synthese.audit.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import ma.enset.synthese.audit.messaging.CreditEvent;
import org.hibernate.annotations.Immutable;

/**
 *
 * @author Zakariae ELGHOUALI
 */
@Entity
@Immutable
@Table(name = "audit_entries")
public class AuditEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 36)
    private String eventId;

    @Column(nullable = false, length = 32)
    private String eventType;

    @Column(nullable = false, length = 32)
    private String reference;

    @Column(nullable = false)
    private Long customerId;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private int durationMonths;

    @Column(nullable = false, length = 16)
    private String channel;

    @Column(nullable = false, length = 16)
    private String status;

    @Column(length = 500)
    private String reason;

    @Column(nullable = false)
    private Instant occurredAt;

    @Column(nullable = false)
    private Instant recordedAt;

    protected AuditEntry() {
    }

    public AuditEntry(CreditEvent event, Instant recordedAt) {
        this.eventId = event.eventId().toString();
        this.eventType = event.eventType();
        this.reference = event.reference();
        this.customerId = event.customerId();
        this.amount = event.amount();
        this.durationMonths = event.durationMonths();
        this.channel = event.channel();
        this.status = event.status();
        this.reason = event.reason();
        this.occurredAt = event.occurredAt();
        this.recordedAt = recordedAt;
    }

    public String getEventId() {
        return eventId;
    }

    public String getEventType() {
        return eventType;
    }

    public String getReference() {
        return reference;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public int getDurationMonths() {
        return durationMonths;
    }

    public String getChannel() {
        return channel;
    }

    public String getStatus() {
        return status;
    }

    public String getReason() {
        return reason;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public Instant getRecordedAt() {
        return recordedAt;
    }
}
