package ma.enset.synthese.notification.repo;

import java.util.List;
import java.util.Optional;
import ma.enset.synthese.notification.domain.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 *
 * @author Zakariae ELGHOUALI
 */
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    boolean existsByEventId(String eventId);

    @Query("""
        select n from Notification n where n.customerId = :customerId
        order by case when n.readAt is null then 0 else 1 end, n.id desc
        limit 100
        """)
    List<Notification> latestUnreadFirst(@Param("customerId") Long customerId);

    long countByCustomerIdAndReadAtIsNull(Long customerId);

    Optional<Notification> findByIdAndCustomerId(Long id, Long customerId);
}
