package ma.enset.synthese.chatbot.telegram;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 *
 * @author Yousef ELHAID
 */
@Component
public class TelegramApi {

    private final RestClient http;
    private final TelegramProperties properties;

    public TelegramApi(TelegramProperties properties) {
        this.properties = properties;
        JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory(
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
        requests.setReadTimeout(properties.pollTimeout().plusSeconds(10));
        this.http = RestClient.builder().requestFactory(requests).build();
    }

    public record Button(String label, String data) {
    }

    private record Updates(List<TelegramUpdate> result) {
    }

    public List<TelegramUpdate> updatesFrom(long offset) {
        Updates updates = call("getUpdates", Map.of(
            "offset", offset,
            "timeout", properties.pollTimeout().toSeconds(),
            "allowed_updates", List.of("message", "callback_query")), Updates.class);
        return updates == null || updates.result() == null ? List.of() : updates.result();
    }

    public void send(long chatId, String text, Button... buttons) {
        if (buttons.length == 0) {
            call("sendMessage", Map.of("chat_id", chatId, "text", text), Void.class);
            return;
        }
        List<Map<String, String>> row = Arrays.stream(buttons)
            .map(button -> Map.of("text", button.label(), "callback_data", button.data()))
            .toList();
        call("sendMessage", Map.of("chat_id", chatId, "text", text,
            "reply_markup", Map.of("inline_keyboard", List.of(row))), Void.class);
    }

    public void acknowledge(String buttonTapId) {
        call("answerCallbackQuery", Map.of("callback_query_id", buttonTapId), Void.class);
    }

    private <T> T call(String method, Map<String, Object> body, Class<T> type) {
        try {
            return http.post()
                .uri(properties.apiUrl() + "/bot{token}/{method}", properties.token(), method)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(type);
        } catch (RestClientResponseException refused) {
            throw new TelegramUnavailableException(method + " HTTP " + refused.getStatusCode().value());
        } catch (RestClientException failure) {
            throw new TelegramUnavailableException(method + " " + failure.getClass().getSimpleName());
        }
    }
}
