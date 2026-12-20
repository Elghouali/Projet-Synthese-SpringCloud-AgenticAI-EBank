package ma.enset.synthese.chatbot.mcp;

import io.modelcontextprotocol.spec.McpTransportSessionNotFoundException;
import java.io.IOException;
import java.net.http.HttpTimeoutException;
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
        try {
            return call.get();
        } catch (RuntimeException failure) {
            if (!isLost(failure)) {
                throw failure;
            }
            LOG.info("MCP server was restarted, opening a new session");
            return call.get();
        }
    }

    private static boolean isLost(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof HttpTimeoutException) {
                return false;
            }
            if (cause instanceof McpTransportSessionNotFoundException || cause instanceof IOException) {
                return true;
            }
        }
        return false;
    }
}
