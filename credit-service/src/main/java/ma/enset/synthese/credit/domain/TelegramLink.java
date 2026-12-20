package ma.enset.synthese.credit.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 *
 * @author Yousef ELHAID
 */
@Entity
@Table(name = "telegram_links")
public class TelegramLink {

    @Id
    private Long telegramUserId;

    @Column(nullable = false, updatable = false)
    private Long customerId;

    @Column(nullable = false, updatable = false)
    private Instant linkedAt;

    protected TelegramLink() {
    }

    public TelegramLink(Long telegramUserId, Long customerId, Instant linkedAt) {
        this.telegramUserId = telegramUserId;
        this.customerId = customerId;
        this.linkedAt = linkedAt;
    }

    public String maskedTelegramId() {
        String id = String.valueOf(telegramUserId);
        return "•••" + id.substring(Math.max(0, id.length() - 3));
    }

    public Long getTelegramUserId() {
        return telegramUserId;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public Instant getLinkedAt() {
        return linkedAt;
    }
}
