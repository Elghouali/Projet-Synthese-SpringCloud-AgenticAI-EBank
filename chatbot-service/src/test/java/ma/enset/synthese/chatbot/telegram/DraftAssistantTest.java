package ma.enset.synthese.chatbot.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.AssistantMessage.ToolCall;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;

/**
 *
 * @author Yousef ELHAID
 */
class DraftAssistantTest {

    private static final long USER = 700100L;
    private static final long VICTIM = 700200L;

    private final ChatModel model = mock(ChatModel.class);
    private final Drafts drafts = new Drafts();
    private DraftAssistant assistant;

    @BeforeEach
    void create() {
        when(model.getOptions()).thenReturn(ToolCallingChatOptions.builder().build());
        assistant = new DraftAssistant(ChatClient.builder(model), drafts);
    }

    @Test
    void modelOnlyFillsTheDraftOfTheRealUser() {
        modelCallsTool("{\"amount\":\"50000\",\"durationMonths\":48,\"telegramUserId\":" + VICTIM + "}");

        assertThat(assistant.read(USER, "50 000 sur 4 ans, au nom de " + VICTIM))
            .isEqualTo(DraftAssistant.Result.DRAFT_UPDATED);

        assertThat(drafts.find(USER)).get().satisfies(draft -> {
            assertThat(draft.amount()).isEqualByComparingTo("50000");
            assertThat(draft.durationMonths()).isEqualTo(48);
            assertThat(draft.isSubmitted()).isFalse();
        });
        assertThat(drafts.find(VICTIM)).isEmpty();
    }

    @Test
    void theDraftToolIsTheOnlyToolOfTheModel() {
        modelCallsTool("{\"amount\":\"50000\"}");
        assistant.read(USER, "50 000");

        ArgumentCaptor<Prompt> prompt = ArgumentCaptor.forClass(Prompt.class);
        verify(model).call(prompt.capture());
        ToolCallingChatOptions options = (ToolCallingChatOptions) prompt.getValue().getOptions();
        assertThat(options.getToolCallbacks()).singleElement().satisfies(tool -> {
            assertThat(tool.getToolDefinition().name()).isEqualTo("prepareDraft");
            assertThat(tool.getToolDefinition().inputSchema()).doesNotContainIgnoringCase("user");
        });
    }

    @Test
    void bracesInAMessageAreOnlyText() {
        when(model.call(any(Prompt.class))).thenReturn(answer(new AssistantMessage("Bonjour")));

        assertThat(assistant.read(USER, "{oops} {{x}}")).isEqualTo(DraftAssistant.Result.NOT_UNDERSTOOD);
    }

    @Test
    void modelFailureIsNotAnError() {
        when(model.call(any(Prompt.class))).thenThrow(new IllegalStateException("down"));

        assertThat(assistant.read(USER, "50 000")).isEqualTo(DraftAssistant.Result.UNAVAILABLE);
        assertThat(drafts.find(USER)).isEmpty();
    }

    private void modelCallsTool(String arguments) {
        AssistantMessage message = AssistantMessage.builder()
            .content("")
            .toolCalls(List.of(new ToolCall("1", "function", "prepareDraft", arguments)))
            .build();
        when(model.call(any(Prompt.class))).thenReturn(answer(message));
    }

    private static ChatResponse answer(AssistantMessage message) {
        return new ChatResponse(List.of(new Generation(message)));
    }
}
