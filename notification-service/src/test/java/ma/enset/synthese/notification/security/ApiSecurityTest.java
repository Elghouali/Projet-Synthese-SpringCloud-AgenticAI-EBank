package ma.enset.synthese.notification.security;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import ma.enset.synthese.notification.api.NotificationController;
import ma.enset.synthese.notification.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.server.ResponseStatusException;

/**
 *
 * @author Zakariae ELGHOUALI
 */
@WebMvcTest(controllers = NotificationController.class,
    properties = {"spring.cloud.config.enabled=false", "eureka.client.enabled=false"})
@Import(SecurityConfig.class)
class ApiSecurityTest {

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private JwtDecoder decoder;
    @MockitoBean
    private NotificationService service;

    @Test
    void onlyClientsReadNotifications() throws Exception {
        mvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/notifications").with(role("ADVISOR"))).andExpect(status().isForbidden());
        mvc.perform(post("/api/notifications/1/read").with(role("ADVISOR"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/other").with(role("CLIENT"))).andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void customerComesFromTheToken() throws Exception {
        when(service.latest(1L)).thenReturn(List.of());
        when(service.unread(1L)).thenReturn(3L);

        mvc.perform(get("/api/notifications?customerId=2").with(role("CLIENT")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.unread").value(3));
    }

    @Test
    void notificationOfAnotherClientIsNotFound() throws Exception {
        when(service.markRead(9L, 1L)).thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "absente"));

        mvc.perform(post("/api/notifications/9/read").with(role("CLIENT"))).andExpect(status().isNotFound());
        mvc.perform(post("/api/notifications/abc/read").with(role("CLIENT"))).andExpect(status().isBadRequest());
    }

    private static RequestPostProcessor role(String role) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role))
            .jwt(token -> token.claim("customer_id", "1"));
    }
}
