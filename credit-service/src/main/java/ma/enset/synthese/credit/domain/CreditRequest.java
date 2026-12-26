package ma.enset.synthese.credit.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 *
 * @author Dyae Errahmane ZOUHARI
 */
@Entity
@Table(name = "credit_requests")
public class CreditRequest {

    public static final int MAX_REASON_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false, length = 32)
    private String reference;

    @Column(nullable = false, updatable = false)
    private Long customerId;

    @Column(nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, updatable = false)
    private int durationMonths;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, updatable = false, length = 16)
    private CreditChannel channel;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 16)
    private CreditStatus status;

    @Column(nullable = false, updatable = false, length = 128)
    private String idempotencyKey;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(length = MAX_REASON_LENGTH)
    private String reason;

    private Instant decidedAt;

    protected CreditRequest() {
    }

    public CreditRequest(String reference, Long customerId, BigDecimal amount, int durationMonths,
                         CreditChannel channel, String idempotencyKey, Instant createdAt) {
        this.reference = reference;
        this.customerId = customerId;
        this.amount = amount.setScale(2, RoundingMode.UNNECESSARY);
        this.durationMonths = durationMonths;
        this.channel = channel;
        this.idempotencyKey = idempotencyKey;
        this.createdAt = createdAt.truncatedTo(ChronoUnit.MICROS);
        this.status = CreditStatus.PENDING;
    }

    public void decide(CreditDecision decision, String reason, Instant at) {
        if (status != CreditStatus.PENDING) {
            throw new AlreadyDecidedException(reference);
        }
        if (reason == null || reason.isBlank() || reason.strip().length() > MAX_REASON_LENGTH) {
            throw new IllegalArgumentException("Le motif est obligatoire (500 caractères maximum)");
        }
        this.status = decision.toStatus();
        this.reason = reason.strip();
        this.decidedAt = at.truncatedTo(ChronoUnit.MICROS);
    }

    public boolean hasSameTerms(BigDecimal otherAmount, int otherDuration, CreditChannel otherChannel) {
        return amount.compareTo(otherAmount) == 0 && durationMonths == otherDuration && channel == otherChannel;
    }

    public Long getId() {
        return id;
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

    public CreditChannel getChannel() {
        return channel;
    }

    public CreditStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getReason() {
        return reason;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }
}
