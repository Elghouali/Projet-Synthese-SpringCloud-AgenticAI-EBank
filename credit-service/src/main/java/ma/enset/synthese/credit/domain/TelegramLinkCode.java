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
@Table(name = "telegram_link_codes")
public class TelegramLinkCode {

    @Id
    private Long customerId;

    @Column(nullable = false, length = 64)
    private String codeHash;

    @Column(nullable = false)
    private Instant expiresAt;

    private Long usedBy;

    protected TelegramLinkCode() {
    }

    public TelegramLinkCode(Long customerId, String codeHash, Instant expiresAt) {
        this.customerId = customerId;
        this.codeHash = codeHash;
        this.expiresAt = expiresAt;
    }

    public boolean isUsable(Instant now) {
        return usedBy == null && now.isBefore(expiresAt);
    }

    public void use(Long telegramUserId) {
        this.usedBy = telegramUserId;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public Long getUsedBy() {
        return usedBy;
    }
}
