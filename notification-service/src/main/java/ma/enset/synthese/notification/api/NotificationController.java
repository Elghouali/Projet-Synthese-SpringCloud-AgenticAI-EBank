package ma.enset.synthese.notification.api;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import ma.enset.synthese.notification.domain.Notification;
import ma.enset.synthese.notification.security.AccessScope;
import ma.enset.synthese.notification.service.NotificationService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 *
 * @author Zakariae ELGHOUALI
 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notifications;

    public NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    public record NotificationView(Long id, String reference, String status,
                                   @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal amount,
                                   String reason, Instant decidedAt, boolean read) {

        static NotificationView from(Notification notification) {
            return new NotificationView(notification.getId(), notification.getReference(), notification.getStatus(),
                notification.getAmount(), notification.getReason(), notification.getDecidedAt(),
                notification.isRead());
        }
    }

    public record NotificationList(long unread, List<NotificationView> items) {
    }

    @GetMapping
    public NotificationList mine(Authentication authentication) {
        Long customerId = AccessScope.customer(authentication);
        return new NotificationList(notifications.unread(customerId),
            notifications.latest(customerId).stream().map(NotificationView::from).toList());
    }

    @PostMapping("/{id}/read")
    public NotificationView markRead(@PathVariable Long id, Authentication authentication) {
        return NotificationView.from(notifications.markRead(id, AccessScope.customer(authentication)));
    }
}
