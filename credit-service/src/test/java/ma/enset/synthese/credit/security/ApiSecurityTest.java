package ma.enset.synthese.credit.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import ma.enset.synthese.credit.api.CreditController;
import ma.enset.synthese.credit.api.TelegramLinkController;
import ma.enset.synthese.credit.domain.CreditChannel;
import ma.enset.synthese.credit.domain.CreditRequest;
import ma.enset.synthese.credit.domain.TelegramLink;
import ma.enset.synthese.credit.service.CreditService;
import ma.enset.synthese.credit.service.SubmitCredit;
import ma.enset.synthese.credit.service.TelegramLinkService;
import ma.enset.synthese.credit.service.TelegramLinkService.NewCode;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 *
 * @author Dyae Errahmane ZOUHARI
 */
@WebMvcTest(controllers = {CreditController.class, TelegramLinkController.class},
    properties = {"spring.cloud.config.enabled=false", "eureka.client.enabled=false",
        "spring.ai.mcp.server.enabled=false", "app.telegram.bot-username=ebank_demo_bot"})
@Import(SecurityConfig.class)
class ApiSecurityTest {

    private static final String VALID_BODY = "{\"amount\":\"50000.00\",\"durationMonths\":48}";
    private static final String VALID_DECISION = "{\"decision\":\"ACCEPTED\",\"reason\":\"Dossier complet\"}";

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private JwtDecoder decoder;
    @MockitoBean
    private CreditService credits;
    @MockitoBean
    private TelegramLinkService links;

    @Test
    void anonymousIsRejectedEverywhere() throws Exception {
        mvc.perform(get("/api/credits")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/credits/stats")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/credits")).andExpect(status().isUnauthorized());
        verifyNoInteractions(credits);
    }

    @Test
    void clientCannotDecideOrReadStats() throws Exception {
        mvc.perform(get("/api/credits/stats").with(client("1"))).andExpect(status().isForbidden());
        mvc.perform(post("/api/credits/CR-2026-X/decision").with(client("1"))
            .contentType(MediaType.APPLICATION_JSON).content(VALID_DECISION)).andExpect(status().isForbidden());
        verifyNoInteractions(credits);
    }

    @Test
    void advisorCannotSubmit() throws Exception {
        mvc.perform(submission(VALID_BODY).with(advisor())).andExpect(status().isForbidden());
        verifyNoInteractions(credits);
    }

    @Test
    void customerComesFromTheTokenAndNeverFromTheBody() throws Exception {
        when(credits.submit(any())).thenReturn(new CreditRequest("CR-2026-X", 1L, new BigDecimal("50000"), 48,
            CreditChannel.ANGULAR, "unused", Instant.EPOCH));

        mvc.perform(submission("{\"amount\":\"50000.00\",\"durationMonths\":48,\"customerId\":2}").with(client("1")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.amount").value("50000.00"))
            .andExpect(jsonPath("$.status").value("PENDING"));

        ArgumentCaptor<SubmitCredit> command = ArgumentCaptor.forClass(SubmitCredit.class);
        verify(credits).submit(command.capture());
        assertThat(command.getValue().customerId()).isEqualTo(1L);
    }

    @Test
    void clientWithoutVerifiedIdentityIsForbidden() throws Exception {
        mvc.perform(get("/api/credits").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
            .andExpect(status().isForbidden());
        mvc.perform(submission(VALID_BODY).with(client("not-a-number"))).andExpect(status().isForbidden());
        verifyNoInteractions(credits);
    }

    @Test
    void malformedRequestsAreRejectedBeforeTheService() throws Exception {
        mvc.perform(post("/api/credits").with(client("1")).contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
            .andExpect(status().isBadRequest());
        mvc.perform(submission("{\"amount\":\"abc\",\"durationMonths\":48}").with(client("1")))
            .andExpect(status().isBadRequest());
        mvc.perform(submission("{\"durationMonths\":48}").with(client("1"))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/credits?size=1000").with(advisor())).andExpect(status().isBadRequest());
        mvc.perform(get("/api/credits?status=OTHER").with(advisor())).andExpect(status().isBadRequest());
        mvc.perform(get("/api/credits/stats?from=2026-02-02&to=2026-02-01").with(advisor()))
            .andExpect(status().isBadRequest());
        for (String body : new String[] {"{\"decision\":\"ACCEPTED\"}", "{\"decision\":\"ACCEPTED\",\"reason\":\" \"}",
            "{\"decision\":\"PENDING\",\"reason\":\"ok\"}", "{\"reason\":\"ok\"}"}) {
            mvc.perform(post("/api/credits/CR-2026-X/decision").with(advisor())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        }
        verifyNoInteractions(credits);
    }

    @Test
    void onlyTheCreditChannelReachesMcp() throws Exception {
        mvc.perform(post("/mcp")).andExpect(status().isUnauthorized());
        for (String role : new String[] {"CLIENT", "ADVISOR", "MCP_SERVICE", "BOT_ADAPTER"}) {
            mvc.perform(post("/mcp").with(role(role))).andExpect(status().isForbidden());
        }
        mvc.perform(post("/mcp").with(role("CREDIT_CHANNEL"))).andExpect(status().isNotFound());
        mvc.perform(get("/api/credits").with(role("CREDIT_CHANNEL"))).andExpect(status().isForbidden());
    }

    @Test
    void telegramLinkBelongsToTheSignedInClient() throws Exception {
        when(links.createCode(1L)).thenReturn(new NewCode("ABCDEFGH23", Instant.EPOCH));
        when(links.linkOf(1L)).thenReturn(Optional.of(new TelegramLink(123456789L, 1L, Instant.EPOCH)));

        mvc.perform(post("/api/telegram/link-codes")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/telegram/link-codes").with(advisor())).andExpect(status().isForbidden());
        mvc.perform(post("/api/telegram/link-codes").with(client("1")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.deepLink").value("https://t.me/ebank_demo_bot?start=ABCDEFGH23"));
        mvc.perform(get("/api/telegram/link").with(client("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.linked").value(true))
            .andExpect(jsonPath("$.telegramAccount").value("•••789"));
        mvc.perform(delete("/api/telegram/link").with(client("1"))).andExpect(status().isNoContent());
        verify(links).unlink(1L);
    }

    @Test
    void unknownRoutesAreDenied() throws Exception {
        mvc.perform(get("/api/other").with(advisor())).andExpect(status().isForbidden());
        mvc.perform(get("/error").with(advisor())).andExpect(status().isForbidden());
    }

    private static MockHttpServletRequestBuilder submission(String body) {
        return post("/api/credits")
            .header("Idempotency-Key", UUID.randomUUID().toString())
            .contentType(MediaType.APPLICATION_JSON)
            .content(body);
    }

    private static RequestPostProcessor client(String customerId) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))
            .jwt(token -> token.claim("customer_id", customerId));
    }

    private static RequestPostProcessor advisor() {
        return role("ADVISOR");
    }

    private static RequestPostProcessor role(String role) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
