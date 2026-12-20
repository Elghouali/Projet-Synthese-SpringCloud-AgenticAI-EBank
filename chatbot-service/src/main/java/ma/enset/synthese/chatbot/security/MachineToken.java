package ma.enset.synthese.chatbot.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

/**
 *
 * @author Yousef ELHAID
 */
public class MachineToken {

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper mapper;
    private final URI tokenUri;
    private final String clientId;
    private final String secret;
    private String token;
    private Instant refreshAt = Instant.EPOCH;

    public MachineToken(ObjectMapper mapper, String tokenUrl, String clientId, String secret) {
        this.mapper = mapper;
        this.tokenUri = URI.create(tokenUrl);
        this.clientId = clientId;
        this.secret = secret;
    }

    public synchronized String bearer() {
        if (token == null || !Instant.now().isBefore(refreshAt)) {
            refresh();
        }
        return "Bearer " + token;
    }

    private void refresh() {
        String form = "grant_type=client_credentials&client_id=" + encode(clientId) + "&client_secret=" + encode(secret);
        HttpRequest request = HttpRequest.newBuilder(tokenUri)
            .timeout(Duration.ofSeconds(10))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(form))
            .build();
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode json = response.statusCode() == 200 ? mapper.readTree(response.body()) : mapper.nullNode();
            String next = json.path("access_token").asText("");
            if (next.isBlank()) {
                throw new IllegalStateException("MCP identity provider refused the request");
            }
            token = next;
            refreshAt = Instant.now().plusSeconds(Math.max(1, json.path("expires_in").asLong(60) - 30));
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("MCP authorization interrupted");
        } catch (IOException unavailable) {
            throw new IllegalStateException("MCP authorization unavailable");
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
