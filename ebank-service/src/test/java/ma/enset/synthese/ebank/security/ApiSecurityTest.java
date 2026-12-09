package ma.enset.synthese.ebank.security;
import ma.enset.synthese.ebank.api.BankController;
import ma.enset.synthese.ebank.service.AccountService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.Mockito.*;

@WebMvcTest(controllers=BankController.class,properties={"spring.cloud.config.enabled=false","eureka.client.enabled=false","spring.ai.mcp.server.enabled=false"})
@Import(SecurityConfig.class)
@ActiveProfiles("secure")
class ApiSecurityTest {
    @Autowired MockMvc mvc;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean AccountService service;
    @MockitoBean ma.enset.synthese.ebank.service.BankIdempotencyService idempotency;
    @Test void anonymousIsRejected() throws Exception {
        mvc.perform(get("/api/accounts")).andExpect(status().isUnauthorized());
    }
    @Test void clientCannotWrite() throws Exception {
        mvc.perform(post("/api/accounts").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT")).jwt(j->j.claim("customer_id","1"))))
            .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }
    @Test void missingIdentityIsForbidden() throws Exception {
        mvc.perform(get("/api/accounts").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
            .andExpect(status().isForbidden());
    }
    @Test void clientCannotAccessAnotherCustomer() throws Exception {
        mvc.perform(get("/api/accounts?customerId=2").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT")).jwt(j->j.claim("customer_id","1"))))
            .andExpect(status().isNotFound());
        verifyNoInteractions(service);
    }
    @Test void advisorCanList() throws Exception {
        mvc.perform(get("/api/accounts").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADVISOR"))))
            .andExpect(status().isOk());
        verify(service).list();
    }
    @Test void idempotencyConflictPreservesHttp409() throws Exception {
        when(idempotency.execute(anyString(),anyString(),anyList(),any()))
            .thenThrow(new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT,"Idempotency conflict"));
        mvc.perform(post("/api/accounts/a/deposit")
            .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADVISOR")))
            .header("Idempotency-Key",java.util.UUID.randomUUID().toString())
            .contentType("application/json").content("{\"amount\":200}"))
            .andExpect(status().isConflict());
    }
    @Test void externalErrorEndpointRemainsDenied() throws Exception {
        mvc.perform(get("/error").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADVISOR"))))
            .andExpect(status().isForbidden());
    }
    @Test void clientCannotAccessMcp() throws Exception {
        mvc.perform(post("/mcp").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
            .andExpect(status().isForbidden());
    }
}
