package ma.enset.synthese.notification.repo;

import java.util.List;
import java.util.Optional;
import ma.enset.synthese.notification.domain.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 *
 * @author Zakariae ELGHOUALI
 */
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    boolean existsByEventId(String eventId);

    List<Notification> findTop100ByCustomerIdOrderByIdDesc(Long customerId);

    long countByCustomerIdAndReadAtIsNull(Long customerId);

    Optional<Notification> findByIdAndCustomerId(Long id, Long customerId);
}
