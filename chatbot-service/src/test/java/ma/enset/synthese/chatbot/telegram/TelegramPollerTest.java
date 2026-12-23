package ma.enset.synthese.chatbot.telegram;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 *
 * @author Yousef ELHAID
 */
class TelegramPollerTest {

    private final TelegramApi api = mock(TelegramApi.class);
    private final TelegramBot bot = mock(TelegramBot.class);
    private final TelegramPoller poller = new TelegramPoller(api, bot,
        new TelegramProperties("fixture", "http://localhost", Duration.ofSeconds(1)));

    @AfterEach
    void stop() {
        poller.stop();
    }

    @Test
    void unexpectedFailuresDoNotStopTheBot() {
        TelegramUpdate first = new TelegramUpdate(7, null, null);
        TelegramUpdate second = new TelegramUpdate(8, null, null);
        when(api.updatesFrom(anyLong()))
            .thenThrow(new IllegalStateException("unexpected"))
            .thenReturn(List.of(first, second))
            .thenThrow(new TelegramUnavailableException("stopped"));
        doThrow(new IllegalStateException("bad update")).when(bot).handle(first);

        poller.start();

        verify(bot, timeout(8000)).handle(second);
        verify(api, timeout(8000)).updatesFrom(9);
    }
}
