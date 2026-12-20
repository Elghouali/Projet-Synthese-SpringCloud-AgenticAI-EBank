package ma.enset.synthese.chatbot.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.modelcontextprotocol.spec.McpTransportSessionNotFoundException;
import java.net.http.HttpTimeoutException;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;

/**
 *
 * @author Yousef ELHAID
 */
class ReconnectingToolsTest {

    private final ToolCallback tool = mock(ToolCallback.class);
    private final ToolCallback reconnecting =
        new ReconnectingTools(() -> new ToolCallback[] {tool}).getToolCallbacks()[0];

    @Test
    void aRestartedServerIsCalledAgainOnce() {
        when(tool.call(any(), any()))
            .thenThrow(new IllegalStateException(new McpTransportSessionNotFoundException("old")))
            .thenReturn("accounts");

        assertThat(reconnecting.call("{}", null)).isEqualTo("accounts");
        verify(tool, times(2)).call(any(), any());
    }

    @Test
    void otherFailuresAreNotRepeated() {
        when(tool.call(any(), any()))
            .thenThrow(new IllegalStateException(new HttpTimeoutException("slow")));

        assertThatThrownBy(() -> reconnecting.call("{}", null)).isInstanceOf(IllegalStateException.class);
        verify(tool).call(any(), any());
    }
}
