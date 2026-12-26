package ma.enset.synthese.audit.api;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import ma.enset.synthese.audit.domain.AuditEntry;
import ma.enset.synthese.audit.service.AuditService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 *
 * @author Zakariae ELGHOUALI
 */
@RestController
@RequestMapping("/api/audit/credits")
public class AuditController {

    private final AuditService audit;

    public AuditController(AuditService audit) {
        this.audit = audit;
    }

    public record AuditView(String eventId, String eventType, String reference, Long customerId,
                            @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal amount, int durationMonths,
                            String channel, String status, String reason, Instant occurredAt, Instant recordedAt) {

        static AuditView from(AuditEntry entry) {
            return new AuditView(entry.getEventId(), entry.getEventType(), entry.getReference(),
                entry.getCustomerId(), entry.getAmount(), entry.getDurationMonths(), entry.getChannel(),
                entry.getStatus(), entry.getReason(), entry.getOccurredAt(), entry.getRecordedAt());
        }
    }

    @GetMapping("/{reference}")
    public List<AuditView> history(@PathVariable String reference) {
        return audit.history(reference).stream().map(AuditView::from).toList();
    }
}
