package ma.enset.synthese.credit.repo;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import ma.enset.synthese.credit.domain.CreditRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 *
 * @author Dyae Errahmane ZOUHARI
 */
public interface CreditRequestRepository
    extends JpaRepository<CreditRequest, Long>, JpaSpecificationExecutor<CreditRequest> {

    Optional<CreditRequest> findByReference(String reference);

    Optional<CreditRequest> findByCustomerIdAndIdempotencyKey(Long customerId, String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CreditRequest c where c.reference = :reference")
    Optional<CreditRequest> lockByReference(@Param("reference") String reference);

    @Query(nativeQuery = true, value = """
        SELECT COUNT(CASE WHEN status = 'PENDING' THEN 1 END) AS pending,
               COUNT(CASE WHEN status = 'ACCEPTED' THEN 1 END) AS accepted,
               COUNT(CASE WHEN status = 'REJECTED' THEN 1 END) AS rejected,
               AVG(EXTRACT(EPOCH FROM (decided_at - created_at))) AS averageSeconds
        FROM credit_requests
        WHERE created_at >= :from AND created_at < :to
        """)
    StatsRow stats(@Param("from") Instant from, @Param("to") Instant to);

    interface StatsRow {

        long getPending();

        long getAccepted();

        long getRejected();

        Double getAverageSeconds();
    }
}
