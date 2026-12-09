# Spring Boot 4 migration — security remediation
## Baseline
Branch chore/ghcr-distribution at 2ce33a8, CI run 48347378469: all five functional jobs pass; image scan blocks publication on 17 cumulative findings (four distinct CVEs in Spring Web MVC/WebFlux and MCP core). No ignore or severity downgrade. Main remains unchanged.

## Target platform (candidate)
- Java 21 unchanged.
- Spring Boot 4.0.10, Spring Framework 7.0.11 or later as managed by Boot.
- Spring Cloud 2025.1.5 (Boot 4.0-compatible release train).
- Spring AI 2.0.3 (security maintenance line; do not use 2.1 which targets Boot 4.2).
- Springdoc 3.0.x compatible with Boot 4.0; choose released patch after checking the compatibility matrix.
- Prefer coherent BOM-managed versions instead of carrying all Boot 3 overrides blindly.

## Migration sequence
1. Upgrade the parent and module starters; explicitly enable Flyway and required test modules in Boot 4. Resolve compile and test API changes.
2. Preserve the monetary JSON decimal-string contract, transaction semantics, JWT claims/ownership, Keycloak and PostgreSQL migrations. Migrate Jackson 2 usages or use the documented compatibility module temporarily and test exact output.
3. Upgrade the Spring AI client/server dependencies together. Adapt the HTTP request customizer and tool calling configuration to the new MCP APIs; preserve client credentials and read-only tools. Keep wire protocol compatible with the existing fixture and scripts or update tests to assert equivalent behaviors.
4. Run all existing CI checks without weakening assertions or changing security requirements; test the actual images with Trivy HIGH/CRITICAL. Investigate any new findings, do not automatically suppress.
5. Review the migration PR into chore/ghcr-distribution; only then review/merge GHCR PR into main. Publish only from successful main CI. Fresh-registry installation before release.

No new features, no production deployment or real data. If a compatible migration cannot pass the gates, leave publication blocked and document the exact blocker. Main is not a production-ready baseline.

References:
- https://spring.io/blog/2026/11/20/spring-boot-4-0-10-available-now/
- https://docs.spring.io/spring-boot/4.0/system-requirements.html
- https://spring.io/projects/spring-cloud/
- https://spring.io/blog/2026/11/20/spring-ai-2-1-0-GA-available-now/
- https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide
- https://docs.spring.io/spring-ai/reference/2.0/upgrade-notes.html
- https://springdoc.org/faq.html

Status: plan prepared, framework upgrade not yet applied or validated.
