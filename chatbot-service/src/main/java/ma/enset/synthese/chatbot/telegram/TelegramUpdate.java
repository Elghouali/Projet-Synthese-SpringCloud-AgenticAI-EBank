package ma.enset.synthese.chatbot.telegram;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 *
 * @author Yousef ELHAID
 */
public record TelegramUpdate(@JsonProperty("update_id") long updateId, Message message,
                             @JsonProperty("callback_query") ButtonTap buttonTap) {

    public record User(long id) {
    }

    public record Chat(long id, String type) {
    }

    public record Message(User from, Chat chat, String text) {
    }

    public record ButtonTap(String id, User from, Message message, String data) {
    }
}
