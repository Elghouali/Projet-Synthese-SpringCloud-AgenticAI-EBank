package ma.enset.synthese.credit.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import ma.enset.synthese.credit.domain.CreditDecision;
import ma.enset.synthese.credit.domain.CreditLimits;
import ma.enset.synthese.credit.domain.CreditRequest;
import ma.enset.synthese.credit.domain.ReferenceGenerator;
import ma.enset.synthese.credit.messaging.CreditEvent;
import ma.enset.synthese.credit.messaging.CreditOutbox;
import ma.enset.synthese.credit.repo.CreditRequestRepository;
import ma.enset.synthese.credit.repo.CreditRequestRepository.StatsRow;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

/**
 *
 * @author Dyae Errahmane ZOUHARI
 */
@Service
public class CreditService {

    private static final Pattern IDEMPOTENCY_KEY = Pattern.compile("[A-Za-z0-9._-]{16,128}");
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt", "id");

    private final CreditRequestRepository credits;
    private final CreditLimits limits;
    private final ReferenceGenerator references;
    private final CreditOutbox outbox;
    private final Clock clock;
    private final TransactionTemplate transaction;

    public CreditService(CreditRequestRepository credits, CreditLimits limits, ReferenceGenerator references,
                         CreditOutbox outbox, Clock clock, PlatformTransactionManager transactionManager) {
        this.credits = credits;
        this.limits = limits;
        this.references = references;
        this.outbox = outbox;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public CreditRequest submit(SubmitCredit command) {
        if (command.idempotencyKey() == null || !IDEMPOTENCY_KEY.matcher(command.idempotencyKey()).matches()) {
            throw new IllegalArgumentException("En-tête Idempotency-Key invalide");
        }
        limits.check(command.amount(), command.durationMonths());
        return findPrevious(command).orElseGet(() -> createOnce(command));
    }

    public CreditRequest get(String reference, Long visibleCustomerId) {
        return credits.findByReference(reference)
            .filter(credit -> visibleCustomerId == null || visibleCustomerId.equals(credit.getCustomerId()))
            .orElseThrow(CreditService::notFound);
    }

    public Page<CreditRequest> search(CreditFilter filter, int page, int size) {
        return credits.findAll(filter.toSpecification(), PageRequest.of(page, size, NEWEST_FIRST));
    }

    public StatsRow stats(DepositPeriod period) {
        return credits.stats(period.start(), period.end());
    }

    @Transactional
    public CreditRequest decide(String reference, CreditDecision decision, String reason) {
        CreditRequest credit = credits.lockByReference(reference).orElseThrow(CreditService::notFound);
        credit.decide(decision, reason, clock.instant());
        outbox.add(CreditEvent.decided(credit));
        return credit;
    }

    private CreditRequest createOnce(SubmitCredit command) {
        try {
            return Objects.requireNonNull(transaction.execute(status -> create(command)));
        } catch (DataIntegrityViolationException duplicate) {
            return findPrevious(command).orElseThrow(() -> duplicate);
        }
    }

    private CreditRequest create(SubmitCredit command) {
        Instant now = clock.instant();
        String reference = references.next(now.atZone(DepositPeriod.ZONE).getYear());
        CreditRequest credit = credits.saveAndFlush(new CreditRequest(reference, command.customerId(),
            command.amount(), command.durationMonths(), command.channel(), command.idempotencyKey(), now));
        outbox.add(CreditEvent.requested(credit));
        return credit;
    }

    private Optional<CreditRequest> findPrevious(SubmitCredit command) {
        Optional<CreditRequest> previous =
            credits.findByCustomerIdAndIdempotencyKey(command.customerId(), command.idempotencyKey());
        previous.ifPresent(credit -> {
            if (!credit.hasSameTerms(command.amount(), command.durationMonths(), command.channel())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Idempotency-Key déjà utilisée pour une autre demande");
            }
        });
        return previous;
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Demande introuvable");
    }
}
