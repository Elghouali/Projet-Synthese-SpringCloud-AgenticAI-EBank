package ma.enset.synthese.ebank.config;

import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.stereotype.Component;

/** A running HTTP server is not ready until its local service registry knows Customer Service. */
@Component
public class CustomerDiscoveryHealth implements HealthIndicator {
    private final DiscoveryClient discovery;
    public CustomerDiscoveryHealth(DiscoveryClient discovery) { this.discovery = discovery; }
    @Override
    public Health health() {
        try {
            return discovery.getInstances("customer-service").isEmpty()
                ? Health.down().withDetail("customer-service", "not discovered").build()
                : Health.up().build();
        } catch (RuntimeException ex) {
            return Health.down().build();
        }
    }
}
