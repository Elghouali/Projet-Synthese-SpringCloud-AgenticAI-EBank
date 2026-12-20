package ma.enset.synthese.chatbot.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import org.springframework.ai.mcp.customizer.McpClientCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;

@Configuration
public class McpCredentials {
 private final MachineToken token;
 public McpCredentials(ObjectMapper mapper,
   @Value("${MCP_TOKEN_URL:http://localhost:8180/realms/ebank/protocol/openid-connect/token}") String tokenUrl,
   @Value("${MCP_CLIENT_SECRET:local_mcp_demo_only}") String secret){
   this.token=new MachineToken(mapper,tokenUrl,"ebank-mcp",secret);
 }
 @Bean McpClientCustomizer<HttpClientStreamableHttpTransport.Builder> mcpRequestAuthorization(){
  return (name,builder)->builder.httpRequestCustomizer((request,method,endpoint,body,context)->request.setHeader("Authorization",token.bearer()));
 }
}
