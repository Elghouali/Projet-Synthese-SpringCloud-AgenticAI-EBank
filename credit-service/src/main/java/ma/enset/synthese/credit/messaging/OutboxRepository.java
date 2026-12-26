package ma.enset.synthese.credit.messaging;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 *
 * @author Zakariae ELGHOUALI
 */
public interface OutboxRepository extends JpaRepository<OutboxEvent, Long> {

    List<OutboxEvent> findTop100BySentAtIsNullOrderById();
}
