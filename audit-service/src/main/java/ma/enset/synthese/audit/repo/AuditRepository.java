package ma.enset.synthese.audit.repo;

import java.util.List;
import ma.enset.synthese.audit.domain.AuditEntry;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 *
 * @author Zakariae ELGHOUALI
 */
public interface AuditRepository extends JpaRepository<AuditEntry, Long> {

    boolean existsByEventId(String eventId);

    List<AuditEntry> findByReferenceOrderByOccurredAtAscIdAsc(String reference);
}
