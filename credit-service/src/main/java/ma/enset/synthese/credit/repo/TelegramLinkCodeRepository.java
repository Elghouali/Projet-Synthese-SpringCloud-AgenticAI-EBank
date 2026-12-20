package ma.enset.synthese.credit.repo;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import ma.enset.synthese.credit.domain.TelegramLinkCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 *
 * @author Yousef ELHAID
 */
public interface TelegramLinkCodeRepository extends JpaRepository<TelegramLinkCode, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from TelegramLinkCode c where c.codeHash = :codeHash")
    Optional<TelegramLinkCode> lockByCodeHash(@Param("codeHash") String codeHash);
}
