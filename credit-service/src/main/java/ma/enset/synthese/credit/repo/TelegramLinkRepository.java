package ma.enset.synthese.credit.repo;

import java.util.Optional;
import ma.enset.synthese.credit.domain.TelegramLink;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 *
 * @author Yousef ELHAID
 */
public interface TelegramLinkRepository extends JpaRepository<TelegramLink, Long> {

    Optional<TelegramLink> findByCustomerId(Long customerId);

    long deleteByCustomerId(Long customerId);
}
