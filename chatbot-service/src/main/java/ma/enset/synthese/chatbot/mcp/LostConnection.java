package ma.enset.synthese.chatbot.mcp;

import io.modelcontextprotocol.spec.McpError;
import java.net.http.HttpTimeoutException;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 *
 * @author Yousef ELHAID
 */
public final class LostConnection {

    private static final Logger LOG = LoggerFactory.getLogger(LostConnection.class);

    private LostConnection() {
    }

    public static <T> T retryOnce(Supplier<T> call) {
        return retry(1, call);
    }

    public static <T> T retry(int retries, Supplier<T> call) {
        for (int left = retries; ; left--) {
            try {
                return call.get();
            } catch (RuntimeException failure) {
                if (left == 0 || isFinal(failure)) {
                    throw failure;
                }
                LOG.info("MCP call failed, trying again on a new session");
            }
        }
    }

    private static boolean isFinal(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof TimeoutException || cause instanceof HttpTimeoutException
                || cause instanceof McpError) {
                return true;
            }
        }
        return false;
    }
}
