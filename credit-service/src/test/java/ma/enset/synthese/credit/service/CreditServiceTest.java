package ma.enset.synthese.credit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import ma.enset.synthese.credit.domain.AlreadyDecidedException;
import ma.enset.synthese.credit.domain.CreditChannel;
import ma.enset.synthese.credit.domain.CreditDecision;
import ma.enset.synthese.credit.domain.CreditRequest;
import ma.enset.synthese.credit.domain.CreditStatus;
import ma.enset.synthese.credit.repo.CreditRequestRepository;
import ma.enset.synthese.credit.repo.CreditRequestRepository.StatsRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;

/**
 *
 * @author Dyae Errahmane ZOUHARI
 */
@SpringBootTest(properties = {"spring.cloud.config.enabled=false", "eureka.client.enabled=false",
    "app.events.publisher-enabled=false", "spring.kafka.admin.auto-create=false"})
class CreditServiceTest {

    private static final Instant NOW = Instant.parse("2026-07-14T12:00:00Z");

    @Autowired
    private CreditService service;
    @Autowired
    private CreditRequestRepository credits;
    @Autowired
    private JdbcTemplate jdbc;
    @MockitoBean
    private Clock clock;

    @BeforeEach
    void reset() {
        credits.deleteAll();
        when(clock.instant()).thenReturn(NOW);
    }

    @Test
    void sameKeyCreatesOneRequest() {
        String key = key();
        CreditRequest first = service.submit(command(1L, "50000", 48, key));
        CreditRequest replay = service.submit(command(1L, "50000.00", 48, key));

        assertThat(replay.getReference()).isEqualTo(first.getReference());
        assertThat(credits.count()).isOne();
    }

    @Test
    void sameKeyWithOtherTermsIsAConflict() {
        String key = key();
        service.submit(command(1L, "50000", 48, key));

        assertThatThrownBy(() -> service.submit(command(1L, "50001", 48, key)))
            .isInstanceOfSatisfying(ResponseStatusException.class,
                error -> assertThat(error.getStatusCode().value()).isEqualTo(409));
        assertThat(credits.count()).isOne();
    }

    @Test
    void keysAreScopedToTheCustomer() {
        String key = key();
        CreditRequest first = service.submit(command(1L, "50000", 48, key));
        CreditRequest second = service.submit(command(2L, "50000", 48, key));

        assertThat(second.getReference()).isNotEqualTo(first.getReference());
    }

    @Test
    void concurrentSubmissionsWithOneKeyCreateOneRequest() throws Exception {
        SubmitCredit command = command(1L, "70000", 60, key());

        List<String> references = inParallel(6, () -> service.submit(command).getReference());

        assertThat(references).hasSize(6).containsOnly(references.getFirst());
        assertThat(credits.count()).isOne();
    }

    @Test
    void concurrentDecisionsKeepExactlyOne() throws Exception {
        String reference = service.submit(command(1L, "70000", 60, key())).getReference();

        List<String> outcomes = inParallel(6, () -> {
            try {
                service.decide(reference, CreditDecision.ACCEPTED, "Dossier complet");
                return "decided";
            } catch (AlreadyDecidedException alreadyDecided) {
                return "conflict";
            }
        });

        assertThat(outcomes).containsOnlyOnce("decided").filteredOn("conflict"::equals).hasSize(5);
        assertThat(service.get(reference, null).getStatus()).isEqualTo(CreditStatus.ACCEPTED);
    }

    @Test
    void anotherCustomerGetsNotFound() {
        String reference = service.submit(command(1L, "50000", 48, key())).getReference();

        assertThat(service.get(reference, 1L).getReference()).isEqualTo(reference);
        assertThatThrownBy(() -> service.get(reference, 2L))
            .isInstanceOfSatisfying(ResponseStatusException.class,
                error -> assertThat(error.getStatusCode().value()).isEqualTo(404));
    }

    @Test
    void searchIsScopedFilteredAndNewestFirst() {
        String oldest = submitAt("2026-07-10T09:00:00Z", 1L);
        String newest = submitAt("2026-07-12T09:00:00Z", 1L);
        submitAt("2026-07-11T09:00:00Z", 2L);
        service.decide(oldest, CreditDecision.REJECTED, "Dossier incomplet");

        assertThat(references(new CreditFilter(1L, null, DepositPeriod.of(null, null)))).containsExactly(newest, oldest);
        assertThat(references(new CreditFilter(null, null, DepositPeriod.of(null, null)))).hasSize(3);
        assertThat(references(new CreditFilter(1L, CreditStatus.REJECTED, DepositPeriod.of(null, null))))
            .containsExactly(oldest);
    }

    @Test
    void periodIncludesBothDaysInCasablanca() {
        LocalDate day = LocalDate.of(2026, 7, 14);
        DepositPeriod period = DepositPeriod.of(day, day);
        String first = submitAt(period.start().toString(), 1L);
        String last = submitAt(period.end().minusMillis(1).toString(), 1L);
        submitAt(period.start().minusMillis(1).toString(), 1L);
        submitAt(period.end().toString(), 1L);

        assertThat(references(new CreditFilter(null, null, period))).containsExactly(last, first);
        assertThat(service.stats(period).getPending()).isEqualTo(2);
    }

    @Test
    void averageDelayUsesDecidedRequestsOnly() {
        StatsRow empty = service.stats(DepositPeriod.of(null, null));
        assertThat(empty.getPending()).isZero();
        assertThat(empty.getAverageSeconds()).isNull();

        String accepted = service.submit(command(1L, "50000", 48, key())).getReference();
        String rejected = service.submit(command(1L, "60000", 48, key())).getReference();
        service.submit(command(2L, "70000", 48, key()));
        when(clock.instant()).thenReturn(NOW.plusSeconds(100));
        service.decide(accepted, CreditDecision.ACCEPTED, "Accord");
        when(clock.instant()).thenReturn(NOW.plusSeconds(300));
        service.decide(rejected, CreditDecision.REJECTED, "Refus");

        StatsRow stats = service.stats(DepositPeriod.of(null, null));
        assertThat(stats.getPending()).isOne();
        assertThat(stats.getAccepted()).isOne();
        assertThat(stats.getRejected()).isOne();
        assertThat(stats.getAverageSeconds()).isEqualTo(200.0);
    }

    @Test
    void databaseRefusesInconsistentRows() {
        String reference = service.submit(command(1L, "50000", 48, key())).getReference();

        for (String change : List.of("status = 'ACCEPTED'", "status = 'UNKNOWN'", "amount = 0",
            "reason = 'sans décision'", "status = 'REJECTED', reason = '  ', decided_at = created_at")) {
            assertThatThrownBy(() -> jdbc.update("UPDATE credit_requests SET " + change + " WHERE reference = ?", reference))
                .isInstanceOf(DataIntegrityViolationException.class);
        }
    }

    private String submitAt(String instant, Long customerId) {
        when(clock.instant()).thenReturn(Instant.parse(instant));
        return service.submit(command(customerId, "50000", 48, key())).getReference();
    }

    private List<String> references(CreditFilter filter) {
        return service.search(filter, 0, 50).map(CreditRequest::getReference).getContent();
    }

    private static SubmitCredit command(Long customerId, String amount, int months, String key) {
        return new SubmitCredit(customerId, new BigDecimal(amount), months, CreditChannel.ANGULAR, key);
    }

    private static String key() {
        return UUID.randomUUID().toString();
    }

    private static <T> List<T> inParallel(int count, Callable<T> task) throws Exception {
        try (ExecutorService executor = Executors.newFixedThreadPool(count)) {
            List<Future<T>> futures = executor.invokeAll(Collections.nCopies(count, task));
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get());
            }
            return results;
        }
    }
}
