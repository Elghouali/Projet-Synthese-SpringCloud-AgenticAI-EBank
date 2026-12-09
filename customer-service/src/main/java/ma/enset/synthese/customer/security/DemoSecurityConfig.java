package ma.enset.synthese.customer.security;

import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;

/** Temporary regression profile: local synthetic data only. Remove before the secured V1 release. */
@Configuration
@Profile("!secure")
public class DemoSecurityConfig {
    @Bean
    SecurityFilterChain localDemoChain(HttpSecurity http) throws Exception {
        return http.csrf(AbstractHttpConfigurer::disable)
            .authorizeHttpRequests(a -> a.anyRequest().permitAll()).build();
    }
}
