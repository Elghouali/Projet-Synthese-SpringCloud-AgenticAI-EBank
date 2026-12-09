package ma.enset.synthese.chatbot.security;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import java.util.*;

@Configuration
public class SecurityConfig {
 @Bean JwtDecoder decoder(@Value("${JWT_ISSUER:http://localhost:8180/realms/ebank}") String issuer,
                          @Value("${JWT_JWKS:http://localhost:8180/realms/ebank/protocol/openid-connect/certs}") String jwks) {
  NimbusJwtDecoder d=NimbusJwtDecoder.withJwkSetUri(jwks).build();
  d.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(issuer),
      new JwtClaimValidator<List<String>>("aud",a->a!=null && a.contains("ebank-api"))));
  return d;
 }
 @Bean SecurityFilterChain chain(HttpSecurity http) throws Exception {
  JwtAuthenticationConverter roles=new JwtAuthenticationConverter();
  roles.setJwtGrantedAuthoritiesConverter(jwt->{
   Map<String,Object> realm=jwt.getClaimAsMap("realm_access");
   if(realm==null || !(realm.get("roles") instanceof Collection<?> r))return List.of();
   return r.stream().filter(String.class::isInstance).map(String.class::cast)
    .filter(Set.of("ADVISOR","BOT_ADAPTER")::contains)
    .<GrantedAuthority>map(x->new SimpleGrantedAuthority("ROLE_"+x)).toList();
  });
  return http.csrf(AbstractHttpConfigurer::disable).sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
   .authorizeHttpRequests(a->a.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
    .requestMatchers("/actuator/health").permitAll()
    .requestMatchers("/api/chat/**").hasAnyRole("ADVISOR","BOT_ADAPTER")
    .anyRequest().denyAll())
   .oauth2ResourceServer(o->o.jwt(j->j.jwtAuthenticationConverter(roles))).build();
 }
}
