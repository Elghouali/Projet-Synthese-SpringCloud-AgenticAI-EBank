# Production-quality engineering (academic V1)
Not a certified banking platform. Local demo credentials, external services and deployment controls remain limitations.
Release gates: real OIDC, isolation and forged-token denial, strict concurrency/idempotency, rollback and persistence, browser E2E, authenticated MCP, documented clean startup, dependency/secret scanning, recovery drills, review of every finding.
References:
- https://www.rfc-editor.org/rfc/rfc9700.html
- https://api-security.owasp.org/editions/2023/en/0x11-t10/
- https://datatracker.ietf.org/doc/html/draft-ietf-httpapi-idempotency-key-header
- https://scorecard.dev/
Prioritize invariants, fault scenarios, supply-chain checks and evidence over test count. Do not introduce Kafka credit/analytics before V2 group work.
