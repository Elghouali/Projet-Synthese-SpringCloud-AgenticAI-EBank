package ma.enset.synthese.chatbot.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import ma.enset.synthese.chatbot.mcp.CreditMcpClient;
import ma.enset.synthese.chatbot.mcp.CreditMcpClient.LinkOutcome;
import ma.enset.synthese.chatbot.mcp.CreditMcpClient.Submission;
import ma.enset.synthese.chatbot.mcp.CreditUnavailableException;
import ma.enset.synthese.chatbot.telegram.TelegramApi.Button;
import ma.enset.synthese.chatbot.telegram.TelegramUpdate.ButtonTap;
import ma.enset.synthese.chatbot.telegram.TelegramUpdate.Chat;
import ma.enset.synthese.chatbot.telegram.TelegramUpdate.Message;
import ma.enset.synthese.chatbot.telegram.TelegramUpdate.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 *
 * @author Yousef ELHAID
 */
class TelegramBotTest {

    private static final long USER = 700100L;
    private static final Instant NOW = Instant.parse("2026-07-14T12:00:00Z");
    private static final Submission ACCEPTED = new Submission(true, "CR-2026-ABCDEFGHJKLM", null);

    private final TelegramApi api = mock(TelegramApi.class);
    private final CreditMcpClient credit = mock(CreditMcpClient.class);
    private final DraftAssistant assistant = mock(DraftAssistant.class);
    private final Clock clock = mock(Clock.class);
    private final Drafts drafts = new Drafts(clock);
    private final TelegramBot bot = new TelegramBot(api, credit, drafts, assistant);

    @BeforeEach
    void linkedUser() {
        when(clock.instant()).thenReturn(NOW);
        when(credit.isLinked(USER)).thenReturn(true);
    }

    @Test
    void groupsAndForeignChatsAreIgnored() {
        bot.handle(message(USER, new Chat(-55L, "group"), "/credit"));
        bot.handle(message(USER, new Chat(999L, "private"), "/credit"));
        bot.handle(new TelegramUpdate(1, null,
            new ButtonTap("tap", new User(USER), new Message(null, new Chat(-55L, "group"), null), "ok:x")));

        verifyNoInteractions(api, credit);
    }

    @Test
    void unlinkedUserCannotStartARequest() {
        when(credit.isLinked(USER)).thenReturn(false);

        say("/credit");
        assertThat(lastMessage()).contains("n'est pas lié");
        say("je veux 50 000 sur 4 ans");

        assertThat(drafts.find(USER)).isEmpty();
        verifyNoInteractions(assistant);
    }

    @Test
    void deepLinkAndCommandBothSendTheCode() {
        when(credit.link("ABCDEFGH23", USER)).thenReturn(LinkOutcome.LINKED, LinkOutcome.INVALID_CODE);

        say("/start ABCDEFGH23");
        assertThat(lastMessage()).startsWith("Compte lié");
        say("/lier ABCDEFGH23");
        assertThat(lastMessage()).contains("déjà utilisé");
    }

    @Test
    void nothingIsSubmittedBeforeTheConfirmation() {
        String confirm = prepareDraft();
        verify(credit, never()).submit(anyLong(), any(), anyInt(), any());

        tap("no:" + confirm.substring(3));
        tap(confirm);

        assertThat(lastMessage()).contains("n'est plus valable");
        verify(credit, never()).submit(anyLong(), any(), anyInt(), any());
    }

    @Test
    void doubleTapSubmitsOnceWithTheDraftIdAsKey() {
        when(credit.submit(anyLong(), any(), anyInt(), any())).thenReturn(ACCEPTED);
        String confirm = prepareDraft();

        tap(confirm);
        assertThat(lastMessage()).contains(ACCEPTED.reference());
        tap(confirm);

        assertThat(lastMessage()).contains("déjà déposée").contains(ACCEPTED.reference());
        verify(credit).submit(USER, new BigDecimal("50000"), 48, UUID.fromString(confirm.substring(3)));
    }

    @Test
    void retryAfterAnOutageKeepsTheSameKey() {
        when(credit.submit(anyLong(), any(), anyInt(), any()))
            .thenThrow(new CreditUnavailableException("down"))
            .thenReturn(ACCEPTED);
        String confirm = prepareDraft();

        tap(confirm);
        assertThat(lastMessage()).contains("peut-être déposée");
        when(clock.instant()).thenReturn(NOW.plus(Drafts.LIFETIME).plusSeconds(1));
        tap(confirm);

        assertThat(lastMessage()).contains(ACCEPTED.reference());
        verify(credit, atLeastOnce())
            .submit(eq(USER), any(), eq(48), eq(UUID.fromString(confirm.substring(3))));
    }

    @Test
    void lostAnswerBlocksCancelAndNewRequestsUntilTheRetry() {
        when(credit.submit(anyLong(), any(), anyInt(), any()))
            .thenThrow(new CreditUnavailableException("timeout"))
            .thenReturn(ACCEPTED);
        String confirm = prepareDraft();
        tap(confirm);

        for (String text : new String[] {"/annuler", "/credit", "je veux 80 000 sur 5 ans"}) {
            say(text);
            assertThat(lastMessage()).contains("peut-être déposée").doesNotContain("Rien n'a été envoyé");
        }
        tap("no:" + confirm.substring(3));
        assertThat(lastMessage()).contains("peut-être déposée");
        verifyNoInteractionsWithTheModel();

        tap(confirm);
        assertThat(lastMessage()).contains(ACCEPTED.reference());
        say("/credit");
        assertThat(lastMessage()).startsWith("Quel montant");
    }

    @Test
    void changedValuesKillTheOldButton() {
        String old = prepareDraft();
        drafts.complete(USER, new BigDecimal("900000"), null);

        tap(old);

        assertThat(lastMessage()).contains("n'est plus valable");
        verify(credit, never()).submit(anyLong(), any(), anyInt(), any());
    }

    @Test
    void draftExpiresAfterTenMinutes() {
        String confirm = prepareDraft();
        when(clock.instant()).thenReturn(NOW.plus(Drafts.LIFETIME));

        tap(confirm);

        assertThat(lastMessage()).contains("n'est plus valable");
        verify(credit, never()).submit(anyLong(), any(), anyInt(), any());
    }

    @Test
    void invalidValuesAreAskedAgain() {
        say("/credit");
        for (String wrong : new String[] {"beaucoup", "-5", "1e9", "50.000"}) {
            say(wrong);
            assertThat(lastMessage()).startsWith("Montant non compris");
        }
        say("50 000,50 MAD");
        say("longtemps");
        assertThat(lastMessage()).startsWith("Durée non comprise");
        say("4 ans");
        assertThat(lastMessage()).contains("50 000,50 MAD").contains("48 mois");
    }

    @Test
    void modelDownPointsToTheGuidedFlow() {
        when(assistant.read(USER, "je veux un crédit")).thenReturn(DraftAssistant.Result.UNAVAILABLE);

        say("je veux un crédit");

        assertThat(lastMessage()).contains("/credit");
    }

    private void verifyNoInteractionsWithTheModel() {
        verify(assistant, never()).read(anyLong(), any());
    }

    private String prepareDraft() {
        say("/credit");
        say("50 000");
        say("48");
        ArgumentCaptor<Button> buttons = ArgumentCaptor.forClass(Button.class);
        verify(api, atLeastOnce()).send(eq(USER), any(), buttons.capture(), any(Button.class));
        return buttons.getValue().data();
    }

    private void say(String text) {
        bot.handle(message(USER, new Chat(USER, "private"), text));
    }

    private void tap(String data) {
        bot.handle(new TelegramUpdate(1, null,
            new ButtonTap("tap", new User(USER), new Message(null, new Chat(USER, "private"), null), data)));
    }

    private String lastMessage() {
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(api, atLeastOnce()).send(eq(USER), text.capture(), any(Button[].class));
        return text.getValue();
    }

    private static TelegramUpdate message(long from, Chat chat, String text) {
        return new TelegramUpdate(1, new Message(new User(from), chat, text), null);
    }
}
