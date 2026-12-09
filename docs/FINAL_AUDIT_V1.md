# Audit final V1 — E-Bank (macro et micro)

Date : 9 décembre 2026. Périmètre : projet académique V1, données fictives, exécution locale. Référence auditée : `a5d019de8acbaf75b6367e3676156382cf1aad4e` (PR #1). Ce document est un audit statique ciblé des composants et des configurations, complété par les preuves CI existantes, pas un pentest ni une certification de production.

## Verdict et preuves

[CI de référence](https://github.com/Elghouali/Projet-Synthese-SpringCloud-AgenticAI-EBank/actions/runs/48317562673) : 4/4 jobs réussis, 25 tests Java (dernière suite comptabilisée sur 996e5e0, aucun nouveau test Java dans les commits suivants) et 21 lignes PASS dans l'intégration finale. Les lignes PASS représentent des groupes d'assertions, pas une mesure de couverture.

- OAuth réel via navigateur, rejet JWT falsifié, contrôle des rôles et ownership, y compris accès direct aux services.
- Dépôts et retraits concurrents, idempotence, conflit de clé, virements bidirectionnels concurrents (16), conservation des soldes, rollback sur dépassement du solde maximal du bénéficiaire et réutilisation de clé après échec.
- Panne et reprise Customer, compte non créé pendant l'échec, persistance après redémarrage EBank.
- MCP authentifié, inventaire des outils et appel réel. Chatbot et bots autorisés via JWT; modèle déterministe simulé, panne fournisseur et reprise.
- Connexion/déconnexion Angular conseiller et client. Pas encore un test navigateur de toutes les mutations métier.
- Pas de test réel du modèle externe ou de livraison Telegram/Discord; pas de mesure de performance, de couverture, ni de scan de sécurité achevé.

**Verdict : socle fonctionnel validé en CI, release finale conditionnée par la fermeture des constats P1 et la documentation honnête des limites.**

## Audit macro

| Domaine | État | Justification |
|---|---|---|
| Architecture | Conforme au périmètre | 6 modules Maven (discovery, config, gateway, customer, ebank, chatbot), Angular et adaptateurs optionnels |
| Communication | Validée | Eureka, Gateway, Feign, circuit breaker; routage et rétablissement vérifiés |
| Données | Validées avec réserve P1 | PostgreSQL indépendant, Flyway, transactions; suppression inter-service non cohérente |
| Sécurité | Validée sur cas testés | JWT, signature, issuer, audience, rôles et claim customer_id provisionné; MCP_SERVICE et BOT_ADAPTER distincts |
| Exploitation | Adaptée au laboratoire | Compose, healthchecks, ports loopback, volumes; mono-instance, HTTP et Keycloak start-dev |
| AI | Validée en environnement simulé | Appel MCP réel, modèle fixture; pas d'évaluation de la qualité du LLM réel |
| Évolutivité | Limite acceptée V1 | Pas de pagination, réplication, HA ou métriques de charge; ne pas ajouter Kafka avant V2 |
| Distribution | À faire | Pas de workflow GHCR/release dans l'arbre audité, npm sans lockfile |

Décision : conserver le monorepo et la séparation actuelle. Ne pas ajouter d'infrastructure hors sujet.

## Audit micro — constats et plan de remédiation

P1 = à corriger avant release ou décision explicite de périmètre. P2 = amélioration raisonnable, à traiter dans le lot de finalisation si possible. P3 = limite assumée pour V1.

| ID | Priorité | Source et constat | Correction / critère d'acceptation |
|---|---|---|---|
| M01 | P1 | CustomerService.delete supprime physiquement sans contrôler les comptes EBank; CustomerController expose DELETE. Une identité Keycloak peut aussi continuer à référencer un ID supprimé. | Pour V1, privilégier la désactivation documentée du DELETE physique (409 sur client existant, 404 absent) si compatible avec le sujet; sinon définir une vraie politique de cycle de vie coordonnée. Ne pas prétendre qu'un simple GET préliminaire garantit l'intégrité concurrente. Tester refus et conservation des données. |
| M02 | P1 | app.component.ts selectAccount ne vide pas l'historique et n'écarte pas les réponses HTTP arrivées dans le désordre. Un changement rapide A→B peut afficher les opérations A sous B. | Effacer l'historique lors du changement, annuler/ignorer les réponses obsolètes, n'afficher que la sélection courante; test Playwright avec réponse A retardée. |
| M03 | P1 | Angular Account.balance et Operation.amount sont des number; le backend accepte NUMERIC(19,2) au-delà de la précision sûre JavaScript. totalBalance additionne des flottants. | Conserver les montants sous forme décimale exacte jusqu'à l'affichage et limiter/valider les entrées; ou définir une limite métier commune explicite avec preuve. Tester grandes valeurs et centimes sans arrondi accidentel. |
| M04 | P1 | package.json contient des versions flottantes; aucun package-lock.json, Dockerfile et CI utilisent npm install. | Générer lockfile authentique avec npm 22/Node 22, le committer; utiliser npm ci en CI et Docker. Ne pas fabriquer un lockfile manuellement. |
| M05 | P1 | CI ne contient pas de contrôle dédié des vulnérabilités/secrets; docs/PRODUCTION_QUALITY.md en fait un gate. | Exécuter un scan dépendances et secrets (périmètre défini), documenter les résultats, traiter les alertes pertinentes; ne pas confondre absence de scan et absence de vulnérabilité. Vérifier révocation de toute ancienne clé exposée sans l'imprimer. |
| M06 | P2 | Angular bearerInterceptor refresh sans traitement explicite de l'expiration; browser-smoke ne teste que login/logout et visibilité des rôles. | Redirection de reconnexion si refresh impossible; test mutation UI, erreurs 409 et expiration selon scénario raisonnable. |
| M07 | P2 | PostgreSQL account_operations sans FK source/destination locales ni CHECK sur type d'opération; BankIdempotency.response_json nullable par conception pendant transaction. | Migration Flyway supplémentaire pour FK locales et type si utile, après vérification des données; ne pas modifier une migration déjà appliquée. La transaction de l'idempotence est testée. |
| M08 | P2 | Dockerfile Java exécute sous utilisateur par défaut; images de base à tags mutables; nginx.conf sans en-têtes de protection et cible Gateway résolue par nom. | Utilisateur non-root Java, images versionnées autant que raisonnable, en-têtes prudents, vérifier comportement nginx si Gateway recréée; pas de promesse de hardening complet. |
| M09 | P2 | CustomerService.update n'a pas de verrou/version métier; création et mise à jour via DTO correctement validées mais collision update non testée. | Test duplicate/create/update, définir comportement last-write-wins pour laboratoire ou version optimiste si nécessaire. |
| M10 | P2 | bank_idempotency et listes/findAll croissent sans limite. | Documenter rétention et pagination pour une évolution future; ne pas supprimer des clés sans définir fenêtre de rejeu. |
| M11 | P2 | README contient diagramme MCP obsolète et indications de validation dépassées; RAPPORT_PROJET.md décrit H2 et statut non vérifié; Postman manque un exemple de transfert et instructions d'acquisition de jeton. | Harmoniser README, rapport, collection Postman et preuves CI; documenter démarrage, validation, arrêt, limites, et scénario de démonstration. |
| M12 | P3 | Bots allowlist de démonstration, identité technique partagée; accès MCP global read-only réservé aux opérateurs de confiance; pas de vérification réelle des plateformes externes. | Ne pas utiliser de vraies données; tester avec clés de démonstration personnelles; liaison Telegram à un client spécifique réservée V2. |
| M13 | P3 | Keycloak start-dev HTTP, mots de passe de fixtures publics, Eureka/Config en loopback, absence HA/backup automatisé/rate limiting. | Limite locale explicitement assumée; pas de déploiement partagé sans reconfiguration. |

## Points forts du code inspecté

- BankController : validation DTO et clé d'idempotence obligatoire; AccountService : BigDecimal, limites et ordre déterministe des verrous; BankIdempotencyService : insertion de la clé, mutation et réponse dans la même transaction.
- CustomerService : normalisation email, contrainte d'unicité insensible à la casse PostgreSQL, service métier séparé du contrôleur.
- AccessScope : identité issue du JWT signé, absence d'identité vérifiée rejetée, contrôles serveur indépendants du navigateur.
- ChatController / McpCredentials : séparation des rôles et renouvellement token, retour 503 sans divulgation des secrets. Fixture OpenAI vérifie un vrai aller-retour MCP.
- Les migrations utilisent des contraintes de solde non négatif et des index. Les tests de concurrence et de panne ont des assertions sur les invariants, pas uniquement sur les codes HTTP.

## Gate de clôture V1

1. Résoudre M01–M05 ou documenter explicitement une restriction de périmètre compatible avec le sujet; traiter M11. Les autres constats sont à arbitrer selon le temps disponible.
2. Rejouer la CI complète sur le commit candidat et conserver les liens de preuve.
3. Lancer localement les commandes README et vérifier le vrai modèle/bots si les identifiants sont disponibles; sinon indiquer non vérifié.
4. Revue de la PR, fusion main seulement après validation; publier les images GHCR et la release versionnée après la CI main. Vérifier le démarrage depuis les images publiées.
5. Ensuite seulement démarrer le crédit/Kafka/analytics V2 en groupe.

Cet audit n'introduit aucun changement fonctionnel. Les constats restent ouverts jusqu'à leur correction et validation.
