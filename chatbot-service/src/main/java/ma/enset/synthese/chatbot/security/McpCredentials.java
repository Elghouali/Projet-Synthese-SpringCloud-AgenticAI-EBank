package ma.enset.synthese.chatbot.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import org.springframework.ai.mcp.customizer.McpClientCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.*;

@Configuration
public class McpCredentials {
 private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
 private final ObjectMapper mapper;
 private final URI tokenUri;
 private final String secret;
 private String token;
 private Instant refreshAt=Instant.EPOCH;
 public McpCredentials(ObjectMapper mapper,
   @Value("${MCP_TOKEN_URL:http://localhost:8180/realms/ebank/protocol/openid-connect/token}") String tokenUrl,
   @Value("${MCP_CLIENT_SECRET:local_mcp_demo_only}") String secret){
   this.mapper=mapper;this.tokenUri=URI.create(tokenUrl);this.secret=secret;
 }
 @Bean McpClientCustomizer<HttpClientStreamableHttpTransport.Builder> mcpRequestAuthorization(){
  return (name,builder)->builder.httpRequestCustomizer((request,method,endpoint,body,context)->request.setHeader("Authorization","Bearer "+accessToken()));
 }
 private synchronized String accessToken(){
  if(token!=null && Instant.now().isBefore(refreshAt))return token;
  try {
   String form="grant_type=client_credentials&client_id=ebank-mcp&client_secret="+URLEncoder.encode(secret,StandardCharsets.UTF_8);
   var request=HttpRequest.newBuilder(tokenUri).timeout(Duration.ofSeconds(10))
     .header("Content-Type","application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(form)).build();
   var response=http.send(request,HttpResponse.BodyHandlers.ofString());
   if(response.statusCode()!=200)throw new IllegalStateException("MCP identity provider unavailable");
   var json=mapper.readTree(response.body());
   String next=json.path("access_token").asText("");
   if(next.isBlank())throw new IllegalStateException("MCP token missing");
   token=next;refreshAt=Instant.now().plusSeconds(Math.max(1,json.path("expires_in").asLong(60)-30));
   return token;
  }catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IllegalStateException("MCP authorization interrupted");}
  catch(Exception ex){throw new IllegalStateException("MCP authorization unavailable");}
 }
}
