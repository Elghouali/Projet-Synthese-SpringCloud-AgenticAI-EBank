package ma.enset.synthese.notification.service;

import java.time.Clock;
import java.util.List;
import ma.enset.synthese.notification.domain.Notification;
import ma.enset.synthese.notification.messaging.CreditEvent;
import ma.enset.synthese.notification.repo.NotificationRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 *
 * @author Zakariae ELGHOUALI
 */
@Service
public class NotificationService {

    private final NotificationRepository notifications;
    private final Clock clock;

    public NotificationService(NotificationRepository notifications, Clock clock) {
        this.notifications = notifications;
        this.clock = clock;
    }

    public void notifyDecision(CreditEvent event) {
        String eventId = event.eventId().toString();
        if (notifications.existsByEventId(eventId)) {
            return;
        }
        try {
            notifications.saveAndFlush(new Notification(eventId, event.customerId(), event.reference(),
                event.status(), event.amount(), event.reason(), event.decidedAt(), clock.instant()));
        } catch (DataIntegrityViolationException conflict) {
            if (!notifications.existsByEventId(eventId)) {
                throw conflict;
            }
        }
    }

    public List<Notification> latest(Long customerId) {
        return notifications.findTop100ByCustomerIdOrderByIdDesc(customerId);
    }

    public long unread(Long customerId) {
        return notifications.countByCustomerIdAndReadAtIsNull(customerId);
    }

    @Transactional
    public Notification markRead(Long id, Long customerId) {
        Notification notification = notifications.findByIdAndCustomerId(id, customerId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification introuvable"));
        notification.markRead(clock.instant());
        return notification;
    }
}
