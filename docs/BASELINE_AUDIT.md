# Audit initial — E-Bank

Référence : commit 8f6ef740f16d7bd93539ac0d04bb0ec0e5d3e7ac, branche main au 9 décembre 2026. Inspection statique et historique CI, sans exécution intégrée ni pentest.

| Domaine | Constat initial | Suite |
|---|---|---|
| Architecture | 6 services Spring Boot, Angular 19, Eureka, Config, Feign, MCP | Réutiliser |
| Métier | BigDecimal, transactions JPA, verrous déterministes | Préserver, compléter tests |
| Sécurité | REST/MCP sans authentification ni ownership | Keycloak, rôles et isolation serveur |
| Données | H2 mémoire, pas de migrations | PostgreSQL/Flyway et données fictives |
| Telegram | Allowlist, pas d'identité liée ni confirmation persistante | Lien à usage unique et machine à états |
| CI | 4 runs réussis, Maven/Angular/compileall ; smoke scripts non exécutés | CI Docker + REST/MCP |
| Déploiement | Ports internes publiés, pas de healthchecks Compose | Bind loopback initial ; réseau interne/readiness à finaliser |
| V2 | Crédit, Kafka, notifications, analytics absents | Implémenter par lots |

## Préparation proposée
- Ajouter une intégration Docker/REST/MCP dans GitHub Actions ; vérifier le résultat réel.
- Limiter les ports publiés à 127.0.0.1 ; ce n'est pas une sécurité applicative.
- Ajouter des tests d'invariants et un scénario de retrait refusé.
- Établir les règles de collaboration avant de développer la V2.

## Gate avant démarrage du groupe
CI verte sur la PR de préparation, lancement local, résultats REST/MCP reproductibles et revue par un pair. La sécurité complète n'est pas acquise ; les données restent fictives.
