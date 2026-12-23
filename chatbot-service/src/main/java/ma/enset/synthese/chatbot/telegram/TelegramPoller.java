package ma.enset.synthese.chatbot.telegram;

import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

/**
 *
 * @author Yousef ELHAID
 */
@Component
public class TelegramPoller implements SmartLifecycle {

    private static final Logger LOG = LoggerFactory.getLogger(TelegramPoller.class);
    private static final Duration PAUSE_AFTER_FAILURE = Duration.ofSeconds(3);

    private final TelegramApi api;
    private final TelegramBot bot;
    private final TelegramProperties properties;
    private volatile Thread worker;

    public TelegramPoller(TelegramApi api, TelegramBot bot, TelegramProperties properties) {
        this.api = api;
        this.bot = bot;
        this.properties = properties;
    }

    @Override
    public boolean isAutoStartup() {
        return properties.enabled();
    }

    @Override
    public void start() {
        LOG.info("Telegram bot started, private chats only");
        worker = Thread.ofPlatform().name("telegram-poller").daemon().unstarted(this::poll);
        worker.start();
    }

    @Override
    public void stop() {
        Thread current = worker;
        worker = null;
        if (current != null) {
            current.interrupt();
        }
    }

    @Override
    public boolean isRunning() {
        return worker != null;
    }

    private void poll() {
        long offset = 0;
        while (worker == Thread.currentThread()) {
            try {
                List<TelegramUpdate> updates = api.updatesFrom(offset);
                for (TelegramUpdate update : updates) {
                    offset = Math.max(offset, update.updateId() + 1);
                    handle(update);
                }
            } catch (TelegramUnavailableException unavailable) {
                LOG.warn("Telegram unavailable: {}", unavailable.getMessage());
                pause();
            } catch (RuntimeException failure) {
                LOG.warn("Telegram polling failed: {}", failure.getClass().getSimpleName());
                pause();
            }
        }
    }

    private void handle(TelegramUpdate update) {
        try {
            bot.handle(update);
        } catch (RuntimeException failure) {
            LOG.warn("Telegram update skipped: {}", failure.getClass().getSimpleName());
        }
    }

    private void pause() {
        try {
            Thread.sleep(PAUSE_AFTER_FAILURE);
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
        }
    }
}
