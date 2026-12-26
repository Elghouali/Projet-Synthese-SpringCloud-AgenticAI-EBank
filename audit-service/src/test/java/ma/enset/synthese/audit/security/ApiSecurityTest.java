package ma.enset.synthese.audit.security;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import ma.enset.synthese.audit.api.AuditController;
import ma.enset.synthese.audit.service.AuditService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 *
 * @author Zakariae ELGHOUALI
 */
@WebMvcTest(controllers = AuditController.class,
    properties = {"spring.cloud.config.enabled=false", "eureka.client.enabled=false"})
@Import(SecurityConfig.class)
class ApiSecurityTest {

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private JwtDecoder decoder;
    @MockitoBean
    private AuditService service;

    @Test
    void onlyAdvisorsReadTheAudit() throws Exception {
        mvc.perform(get("/api/audit/credits/CR-2026-X")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/audit/credits/CR-2026-X").with(role("CLIENT"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/audit").with(role("ADVISOR"))).andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void advisorReadsButNeverWrites() throws Exception {
        when(service.history("CR-2026-X")).thenReturn(List.of());

        mvc.perform(get("/api/audit/credits/CR-2026-X").with(role("ADVISOR"))).andExpect(status().isOk());
        mvc.perform(post("/api/audit/credits/CR-2026-X").with(role("ADVISOR"))).andExpect(status().isForbidden());
    }

    private static RequestPostProcessor role(String role) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role))
            .jwt(token -> token.claim("customer_id", "1"));
    }
}
