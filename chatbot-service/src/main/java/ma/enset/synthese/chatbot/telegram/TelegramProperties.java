package ma.enset.synthese.chatbot.telegram;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 *
 * @author Yousef ELHAID
 */
@ConfigurationProperties("app.telegram")
public record TelegramProperties(String token, String apiUrl, Duration pollTimeout) {

    public boolean enabled() {
        return token != null && !token.isBlank();
    }

    @Override
    public String toString() {
        return "TelegramProperties[enabled=" + enabled() + "]";
    }
}
