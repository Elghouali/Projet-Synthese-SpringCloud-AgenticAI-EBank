package ma.enset.synthese.chatbot.mcp;

import java.util.Arrays;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;

/**
 *
 * @author Yousef ELHAID
 */
public class ReconnectingTools implements ToolCallbackProvider {

    private static final int BANKING_SERVERS = 2;

    private final ToolCallbackProvider tools;

    public ReconnectingTools(ToolCallbackProvider tools) {
        this.tools = tools;
    }

    @Override
    public ToolCallback[] getToolCallbacks() {
        return Arrays.stream(LostConnection.retry(BANKING_SERVERS, tools::getToolCallbacks))
            .map(ReconnectingTool::new)
            .toArray(ToolCallback[]::new);
    }

    private record ReconnectingTool(ToolCallback tool) implements ToolCallback {

        @Override
        public ToolDefinition getToolDefinition() {
            return tool.getToolDefinition();
        }

        @Override
        public ToolMetadata getToolMetadata() {
            return tool.getToolMetadata();
        }

        @Override
        public String call(String input) {
            return LostConnection.retryOnce(() -> tool.call(input));
        }

        @Override
        public String call(String input, ToolContext context) {
            return LostConnection.retryOnce(() -> tool.call(input, context));
        }
    }
}
