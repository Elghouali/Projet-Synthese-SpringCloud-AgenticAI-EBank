package ma.enset.synthese.gateway.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.*;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import java.util.*;

@Configuration
public class SecurityConfig {
    @Bean
    ReactiveJwtDecoder decoder(@Value("${JWT_ISSUER:http://localhost:8180/realms/ebank}") String issuer,
                               @Value("${JWT_JWKS:http://localhost:8180/realms/ebank/protocol/openid-connect/certs}") String jwks) {
        NimbusReactiveJwtDecoder decoder=NimbusReactiveJwtDecoder.withJwkSetUri(jwks).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(issuer),
            new JwtClaimValidator<List<String>>("aud", a -> a != null && a.contains("ebank-api"))));
        return decoder;
    }
    @Bean
    SecurityWebFilterChain chain(ServerHttpSecurity http) {
        JwtAuthenticationConverter roles=new JwtAuthenticationConverter();
        roles.setJwtGrantedAuthoritiesConverter(jwt -> {
            Map<String,Object> realm=jwt.getClaimAsMap("realm_access");
            if(realm==null || !(realm.get("roles") instanceof Collection<?> values)) return List.of();
            return values.stream().filter(String.class::isInstance).map(String.class::cast)
                .filter(Set.of("CLIENT","ADVISOR","BOT_ADAPTER")::contains)
                .<GrantedAuthority>map(r->new SimpleGrantedAuthority("ROLE_"+r)).toList();
        });
        return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
            .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
            .authorizeExchange(a->a.pathMatchers("/actuator/health","/actuator/health/**").permitAll()
                .pathMatchers("/api/chat","/api/chat/**").hasAnyRole("ADVISOR","BOT_ADAPTER")
                .pathMatchers("/api/customers","/api/customers/**","/api/accounts","/api/accounts/**").hasAnyRole("CLIENT","ADVISOR")
                .pathMatchers("/api/credits","/api/credits/**").hasAnyRole("CLIENT","ADVISOR")
                .pathMatchers("/api/notifications","/api/notifications/**").hasRole("CLIENT")
                .pathMatchers("/api/telegram/**").hasRole("CLIENT")
                .pathMatchers("/api/audit/**").hasRole("ADVISOR")
                .anyExchange().denyAll())
            .oauth2ResourceServer(o->o.jwt(j->j.jwtAuthenticationConverter(new ReactiveJwtAuthenticationConverterAdapter(roles))))
            .build();
    }
}
