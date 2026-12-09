# Collaboration E-Bank V2

Proposition à valider ensemble : groupe de quatre maximum, contributions visibles et équitables. Le dépôt unique est proposé pour réutiliser les six services, Angular, MCP et la CI existants. Aucune extension n'est considérée terminée avant validation.

- Une issue par tâche, un responsable, des critères d'acceptation.
- Branches `feat/<issue>-<nom>` ou `fix/<issue>-<nom>` ; pas de push direct sur main.
- Une PR relue par au moins un autre membre ; CI verte et preuves des scénarios concernés avant fusion.
- Contrats REST/Kafka et migrations convenus avant développement parallèle ; documentation avec le code.
- Aucun secret, jeton, donnée bancaire réelle ou capture inventée dans Git.
- En cas de blocage, prévenir le groupe et proposer une solution ; les décisions sont collectives.
- Chaque membre doit pouvoir expliquer et démontrer son travail.
- Les règles de protection GitHub restent à activer/vérifier avec les droits du propriétaire.

## Lots proposés
1. Architecture, infrastructure, Kafka, analytics, intégration (coordination proposée : Zakariae).
2. Credit Service, règles métier, outbox et tests.
3. Keycloak, identité, Telegram/MCP et tests de sécurité.
4. Angular client/conseiller, notifications, tests E2E et documentation de démonstration.

Les interfaces, la sécurité et la recette sont des responsabilités partagées ; la répartition est à confirmer.
