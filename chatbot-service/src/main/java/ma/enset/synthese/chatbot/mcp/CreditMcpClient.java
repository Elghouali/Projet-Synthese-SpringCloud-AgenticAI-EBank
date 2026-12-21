package ma.enset.synthese.chatbot.mcp;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.Implementation;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import jakarta.annotation.PreDestroy;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import ma.enset.synthese.chatbot.security.MachineToken;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 *
 * @author Yousef ELHAID
 */
@Component
public class CreditMcpClient {

    private final McpSyncClient client;
    private final ObjectMapper mapper;

    public CreditMcpClient(ObjectMapper mapper,
                           @Value("${app.credit-mcp.url}") String url,
                           @Value("${MCP_TOKEN_URL:http://localhost:8180/realms/ebank/protocol/openid-connect/token}")
                           String tokenUrl,
                           @Value("${app.credit-mcp.client-secret}") String secret) {
        MachineToken token = new MachineToken(mapper, tokenUrl, "ebank-credit-channel", secret);
        this.mapper = mapper;
        this.client = McpClient.sync(HttpClientStreamableHttpTransport.builder(url)
                .endpoint("/mcp")
                .connectTimeout(Duration.ofSeconds(5))
                .httpRequestCustomizer((request, method, endpoint, body, context) ->
                    request.setHeader("Authorization", token.bearer()))
                .build())
            .clientInfo(new Implementation("ebank-telegram", "1.0.0"))
            .requestTimeout(Duration.ofSeconds(15))
            .initializationTimeout(Duration.ofSeconds(15))
            .build();
    }

    public enum LinkOutcome {
        LINKED, INVALID_CODE, ALREADY_LINKED, TOO_MANY_ATTEMPTS
    }

    private record LinkResult(LinkOutcome outcome) {
    }

    private record LinkStatus(boolean linked) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Submission(boolean accepted, String reference, String refusal) {
    }

    public LinkOutcome link(String code, long telegramUserId) {
        return call("linkTelegramAccount", Map.of("code", code, "telegramUserId", telegramUserId), LinkResult.class)
            .outcome();
    }

    public boolean isLinked(long telegramUserId) {
        return call("telegramLinkStatus", Map.of("telegramUserId", telegramUserId), LinkStatus.class).linked();
    }

    public Submission submit(long telegramUserId, BigDecimal amount, int durationMonths, UUID draftId) {
        return call("submitCreditRequest", Map.of(
            "telegramUserId", telegramUserId,
            "amount", amount.toPlainString(),
            "durationMonths", durationMonths,
            "idempotencyKey", draftId.toString()), Submission.class);
    }

    @PreDestroy
    void close() {
        client.close();
    }

    private <T> T call(String tool, Map<String, Object> arguments, Class<T> type) {
        CallToolRequest request = CallToolRequest.builder(tool).arguments(arguments).build();
        try {
            CallToolResult result = LostConnection.retryOnce(() -> client.callTool(request));
            if (Boolean.TRUE.equals(result.isError())
                || !(result.content().getFirst() instanceof TextContent content)) {
                throw new CreditUnavailableException("tool error");
            }
            return mapper.readValue(content.text(), type);
        } catch (JsonProcessingException unreadable) {
            throw new CreditUnavailableException("unreadable answer");
        } catch (CreditUnavailableException known) {
            throw known;
        } catch (RuntimeException failure) {
            throw new CreditUnavailableException(failure.getClass().getSimpleName());
        }
    }
}
