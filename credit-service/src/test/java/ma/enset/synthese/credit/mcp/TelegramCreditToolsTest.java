package ma.enset.synthese.credit.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import ma.enset.synthese.credit.domain.CreditChannel;
import ma.enset.synthese.credit.domain.LinkOutcome;
import ma.enset.synthese.credit.domain.TelegramLinkAttempts;
import ma.enset.synthese.credit.mcp.TelegramCreditTools.Submission;
import ma.enset.synthese.credit.repo.CreditRequestRepository;
import ma.enset.synthese.credit.repo.TelegramLinkAttemptsRepository;
import ma.enset.synthese.credit.repo.TelegramLinkCodeRepository;
import ma.enset.synthese.credit.repo.TelegramLinkRepository;
import ma.enset.synthese.credit.service.TelegramLinkService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;

/**
 *
 * @author Yousef ELHAID
 */
@SpringBootTest(properties = {"spring.cloud.config.enabled=false", "eureka.client.enabled=false",
    "app.events.publisher-enabled=false", "spring.kafka.admin.auto-create=false"})
class TelegramCreditToolsTest {

    private static final Instant NOW = Instant.parse("2026-07-14T12:00:00Z");
    private static final Long AMINA = 1L;
    private static final Long YOUSSEF = 2L;
    private static final Long TELEGRAM = 700100L;
    private static final Long OTHER_TELEGRAM = 700200L;

    @Autowired
    private TelegramCreditTools tools;
    @Autowired
    private TelegramLinkService links;
    @Autowired
    private ToolCallbackProvider callbacks;
    @Autowired
    private CreditRequestRepository credits;
    @Autowired
    private TelegramLinkRepository linkRepository;
    @Autowired
    private TelegramLinkCodeRepository codeRepository;
    @Autowired
    private TelegramLinkAttemptsRepository attemptsRepository;
    @Autowired
    private JdbcTemplate jdbc;
    @MockitoBean
    private Clock clock;

    @BeforeEach
    void reset() {
        credits.deleteAll();
        linkRepository.deleteAll();
        codeRepository.deleteAll();
        attemptsRepository.deleteAll();
        when(clock.instant()).thenReturn(NOW);
    }

    @Test
    void noToolAcceptsACustomerIdentifier() {
        assertThat(callbacks.getToolCallbacks())
            .extracting(tool -> tool.getToolDefinition().name())
            .containsExactlyInAnyOrder("linkTelegramAccount", "telegramLinkStatus", "submitCreditRequest");
        assertThat(callbacks.getToolCallbacks())
            .noneMatch(tool -> tool.getToolDefinition().inputSchema().toLowerCase().contains("customerid"));
    }

    @Test
    void codeIsStoredHashedAndLinksOnce() {
        String code = links.createCode(AMINA).value();
        assertThat(code).matches("[2-9A-HJ-NP-Z]{10}");
        assertThat(jdbc.queryForObject("SELECT code_hash FROM telegram_link_codes", String.class))
            .hasSize(64).doesNotContainIgnoringCase(code);

        assertThat(link(code.toLowerCase(), TELEGRAM)).isEqualTo(LinkOutcome.LINKED);
        assertThat(link(code, TELEGRAM)).isEqualTo(LinkOutcome.LINKED);
        assertThat(link(code, OTHER_TELEGRAM)).isEqualTo(LinkOutcome.INVALID_CODE);
        assertThat(tools.telegramLinkStatus(TELEGRAM).linked()).isTrue();
        assertThat(tools.telegramLinkStatus(OTHER_TELEGRAM).linked()).isFalse();
        assertThat(links.customerOf(TELEGRAM)).contains(AMINA);
    }

    @Test
    void expiredReplacedAndWrongCodesAreRefused() {
        String replaced = links.createCode(AMINA).value();
        String expired = links.createCode(AMINA).value();
        assertThat(link(replaced, TELEGRAM)).isEqualTo(LinkOutcome.INVALID_CODE);

        when(clock.instant()).thenReturn(NOW.plus(TelegramLinkService.CODE_LIFETIME));
        assertThat(link(expired, TELEGRAM)).isEqualTo(LinkOutcome.INVALID_CODE);
        assertThat(link("", TELEGRAM)).isEqualTo(LinkOutcome.INVALID_CODE);
        assertThat(link(null, TELEGRAM)).isEqualTo(LinkOutcome.INVALID_CODE);
        assertThat(tools.telegramLinkStatus(TELEGRAM).linked()).isFalse();
    }

    @Test
    void repeatedFailuresBlockEvenAGoodCodeForAWhile() {
        for (int i = 0; i < TelegramLinkAttempts.MAX_FAILURES; i++) {
            assertThat(link("WRONG" + i, TELEGRAM)).isEqualTo(LinkOutcome.INVALID_CODE);
        }
        String code = links.createCode(AMINA).value();
        assertThat(link(code, TELEGRAM)).isEqualTo(LinkOutcome.TOO_MANY_ATTEMPTS);

        when(clock.instant()).thenReturn(NOW.plus(Duration.ofMinutes(16)));
        assertThat(link(links.createCode(AMINA).value(), TELEGRAM)).isEqualTo(LinkOutcome.LINKED);
    }

    @Test
    void oneTelegramAccountMeansOneCustomer() {
        link(links.createCode(AMINA).value(), TELEGRAM);

        assertThat(link(links.createCode(YOUSSEF).value(), TELEGRAM)).isEqualTo(LinkOutcome.ALREADY_LINKED);
        assertThatThrownBy(() -> links.createCode(AMINA)).isInstanceOf(ResponseStatusException.class);
        assertThat(links.customerOf(TELEGRAM)).contains(AMINA);
    }

    @Test
    void unlinkStopsDepositsAndKillsTheOldCode() {
        String code = links.createCode(AMINA).value();
        link(code, TELEGRAM);

        links.unlink(AMINA);

        assertThat(submit(TELEGRAM, "50000.00", UUID.randomUUID()).accepted()).isFalse();
        assertThat(link(code, TELEGRAM)).isEqualTo(LinkOutcome.INVALID_CODE);
        assertThat(credits.count()).isZero();
    }

    @Test
    void depositBelongsToTheLinkedCustomerAndIsCreatedOnce() {
        link(links.createCode(YOUSSEF).value(), TELEGRAM);
        UUID draft = UUID.randomUUID();

        Submission first = submit(TELEGRAM, "50000.00", draft);
        Submission second = submit(TELEGRAM, "50000.00", draft);

        assertThat(first.accepted()).isTrue();
        assertThat(second.reference()).isEqualTo(first.reference());
        assertThat(credits.findAll()).singleElement().satisfies(credit -> {
            assertThat(credit.getCustomerId()).isEqualTo(YOUSSEF);
            assertThat(credit.getChannel()).isEqualTo(CreditChannel.TELEGRAM);
        });
    }

    @Test
    void telegramFollowsTheSameLimitsAsTheWebChannel() {
        link(links.createCode(AMINA).value(), TELEGRAM);

        for (String amount : new String[] {"999.99", "1000000.01", "1e5", "abc", "", null}) {
            Submission submission = submit(TELEGRAM, amount, UUID.randomUUID());
            assertThat(submission.accepted()).isFalse();
            assertThat(submission.refusal()).isNotBlank();
        }
        assertThat(credits.count()).isZero();
    }

    private LinkOutcome link(String code, Long telegramUserId) {
        return tools.linkTelegramAccount(code, telegramUserId).outcome();
    }

    private Submission submit(Long telegramUserId, String amount, UUID draft) {
        return tools.submitCreditRequest(telegramUserId, amount, 48, draft.toString());
    }
}
