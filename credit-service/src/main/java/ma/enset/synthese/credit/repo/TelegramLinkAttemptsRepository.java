package ma.enset.synthese.credit.repo;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import ma.enset.synthese.credit.domain.TelegramLinkAttempts;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 *
 * @author Yousef ELHAID
 */
public interface TelegramLinkAttemptsRepository extends JpaRepository<TelegramLinkAttempts, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from TelegramLinkAttempts a where a.telegramUserId = :telegramUserId")
    Optional<TelegramLinkAttempts> lockById(@Param("telegramUserId") Long telegramUserId);
}
