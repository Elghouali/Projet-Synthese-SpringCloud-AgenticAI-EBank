# E-Bank — Spring Cloud · Angular · MCP

**ENSET Mohammedia — Pr. Mohamed YOUSSFI — projet pédagogique, données fictives uniquement.**

V1 : Customer, EBank, Eureka, Config, Gateway, Angular, Spring AI/MCP. PostgreSQL/Flyway, Keycloak et Angular 21 validés en CI sur le socle 1efb490; les modifications suivantes nécessitent une nouvelle validation. Le crédit, Kafka et Analytics sont réservés à la V2 en groupe.

## Démarrage reproductible (Windows, Linux, macOS)

Prérequis : Git, Docker Desktop/Engine démarré avec Compose v2 supportant `--wait`, Python 3.10+ et Node.js 22 pour la validation ; accès internet lors du premier build. Ports locaux libres : 4200, 8080, 8081, 8082, 8761, 8888, 8180. Utiliser **localhost** et non une adresse IP ou un hôte distant.

```bash
git clone https://github.com/Elghouali/Projet-Synthese-SpringCloud-AgenticAI-EBank.git
cd Projet-Synthese-SpringCloud-AgenticAI-EBank
docker compose up --build -d --wait --wait-timeout 300
docker compose ps
```

Pour examiner la branche avant fusion : `git switch chore/v2-baseline-readiness` avant Compose. Sous Linux, remplacer `python` par `python3` si nécessaire. Les tests créent des comptes fictifs ; ne pas utiliser de données réelles. Aucun jeton OpenAI n'est requis pour le socle.

| URL | Fonction |
|---|---|
| http://localhost:4200 | Angular / connexion OIDC PKCE |
| http://localhost:8180 | Keycloak |
| http://localhost:8080 | Gateway (Bearer JWT requis) |
| http://localhost:8761 | Eureka |
| http://localhost:8888/ebank-service/default | Config Server |

### Comptes locaux fictifs

| Identifiant | Rôle | Mot de passe |
|---|---|---|
| conseiller | ADVISOR, gestion des comptes | EbankDemo-2026! |
| amina | CLIENT, client 1 | EbankDemo-2026! |
| youssef | CLIENT, client 2 | EbankDemo-2026! |

Ces valeurs publiques sont des fixtures de laboratoire, jamais des secrets de production. Keycloak admin local : admin / local_admin_demo_only (modifiable via KEYCLOAK_ADMIN_PASSWORD avant premier import). Les clients consultent exclusivement leurs données ; seuls les conseillers gèrent les comptes. Le claim customer_id est administré côté Keycloak. Les tests utilisent le véritable parcours OAuth code + PKCE et les API vérifient signature, issuer et audience. Les ports publiés sont limités à loopback ; ce mode HTTP/start-dev n'est pas adapté à un serveur partagé.

### Validation complète (facultative pour lancer, obligatoire avant livraison)

Depuis le dossier racine, une fois Compose démarré :

```bash
cd web-client
npm ci --no-audit --no-fund
npx playwright install chromium
cd ..
python scripts/smoke_test.py
python scripts/test_transfers.py
python scripts/test_data_integrity.py
python scripts/test_mcp.py
cd web-client
npm run test:browser
cd ..
```

Node.js 22 est requis pour cette vérification. Sur Linux, utiliser `npx playwright install --with-deps chromium` si les dépendances système manquent. Les scripts REST/MCP obtiennent les jetons utilisateur via Chromium et le véritable parcours Angular/OIDC PKCE (aucun Password Grant). Le scénario navigateur vérifie ensuite l'interface par rôle et la déconnexion. Ne jamais copier les jetons dans les logs.

## Arrêt et diagnostic

```bash
docker compose logs --tail=100 keycloak customer-service ebank-service gateway-service
docker compose down
```

Les volumes PostgreSQL et Keycloak persistent. `docker compose down -v` efface **toutes** les données de cette pile : seulement pour réinitialiser volontairement un environnement fictif. L'import du realm ne remplace pas un realm existant ; conserver les données ou effectuer une migration explicite. Pour une installation propre, utiliser des volumes neufs. Ne jamais relancer automatiquement une écriture bancaire après un timeout.

## AI / Telegram / Discord

Les outils MCP de lecture sont protégés par MCP_SERVICE. Le chatbot utilise OAuth2 client_credentials avec renouvellement de jeton. L'accès au chatbot est réservé au conseiller et au rôle technique BOT_ADAPTER, distinct des droits bancaires. Les bots V1 sont réservés aux opérateurs de démonstration autorisés (pas de liaison client Telegram V2).

Pour activer le modèle réel, créer .env depuis .env.example, remplacer OPENAI_API_KEY par une clé personnelle valide, puis :
```bash
docker compose -f docker-compose.yml -f docker-compose.ai.yml up --build -d --wait --wait-timeout 300
```
Voir [adaptateurs](bot-adapters/README.md). En CI, le modèle est remplacé par une fixture déterministe OpenAI-compatible qui exige un vrai appel MCP. Cela ne valide pas la qualité du modèle réel ni les livraisons Telegram/Discord externes. Les nouveaux clients Keycloak nécessitent un realm neuf ou une migration explicite ; l'import ne remplace pas les realms existants. Les clés réelles restent hors Git.

## Architecture

```mermaid
flowchart TB
 Angular -->|OIDC PKCE| Keycloak
 Angular -->|JWT| Gateway
 Gateway --> Customer
 Gateway --> EBank
 EBank -->|Feign / JWT| Customer
 Customer --> CDB[(PostgreSQL Customer)]
 EBank --> BDB[(PostgreSQL EBank)]
 Keycloak -.-> Gateway & Customer & EBank
 Eureka -.-> Gateway & Customer & EBank
 Config -.-> Gateway & Customer & EBank
 Gateway --> Chatbot
 Chatbot -->|MCP OAuth2 lecture| Customer & EBank
 Keycloak -.-> Chatbot
```

## Validation et limites

`mvn -B clean verify` et `npm run build` depuis web-client sont les checks de compilation. La CI exécute les mêmes commandes Compose et scripts REST/MCP, plus une vérification de persistance après redémarrage. La validation du dernier commit reste requise ; la CI ne garantit pas le fonctionnement sur toutes les configurations matérielles ni la disponibilité d'API externes.

Voir [audit initial](docs/BASELINE_AUDIT.md), [règles de collaboration](CONTRIBUTING.md) et [rapport](RAPPORT_PROJET.md). Sources pédagogiques : cours ENSET, Pr. Mohamed YOUSSFI, projet de synthèse Systèmes Distribués. Aucune fonctionnalité crédit/Kafka V2 n'est implémentée ici.

## Fiabilité des écritures
Les POST de création, dépôt, retrait et virement exigent un en-tête Idempotency-Key (UUID recommandé). Une clé est liée au sujet JWT et à l'empreinte de la commande. Un rejeu identique retourne la réponse initiale ; un contenu différent retourne 409. L'écriture, l'historique et la réponse sont enregistrés dans une transaction unique. Angular conserve la clé des requêtes dont le résultat reste incertain dans la session du navigateur. Dans Postman, renseigner accessToken et générer un UUID différent pour chaque nouvelle commande. Les tests de concurrence vérifient le solde et le nombre d'opérations. Ces scénarios ont été validés sur le socle 1efb490; la dernière CI doit rester verte.
Référence : https://datatracker.ietf.org/doc/html/draft-ietf-httpapi-idempotency-key-header (Internet-Draft, non RFC ; choix local 409 pour une clé réutilisée avec un autre contenu).

### Tests complémentaires (données fictives, environnement de test uniquement)
Après installation de Chromium et démarrage du socle, depuis la racine :
```bash
python scripts/test_transfers.py
python scripts/test_resilience.py
```
Le second script arrête puis redémarre customer-service : ne jamais le lancer sur une instance partagée. Les tests vérifient la conservation des soldes, l'historique, les rejets, le rollback après échec du crédit, l'idempotence et la reprise de service. La CI simule aussi un HTTP 503 du fournisseur AI et vérifie l'isolation des opérations bancaires. Les tests du modèle réel et de Telegram/Discord restent manuels.

### Contrats V1
Les montants REST sont renvoyés comme chaînes décimales (ex. `"1150.00"`), les entrées acceptent une chaîne décimale ou un nombre JSON. Angular conserve les centimes en BigInt. La suppression physique d'un client est refusée (409 si présent, 404 absent) afin de préserver ses comptes et son identité Keycloak. Cette restriction est volontaire pour la V1; le cycle de vie distribué complet reste hors périmètre.

## Qualité et limites V1
[Audit final](docs/FINAL_AUDIT_V1.md) · [Remédiation](docs/AUDIT_REMEDIATION.md) · [CI de référence (5/5)](https://github.com/Elghouali/Projet-Synthese-SpringCloud-AgenticAI-EBank/actions/runs/48331311541).
Le lockfile npm et npm ci verrouillent les dépendances. Le runtime Java est non-root. Gitleaks scanne l'historique (une exception de faux positif documentée) et Trivy les dépendances détectables; la CI de référence ne signale aucune alerte HIGH/CRITICAL dans ce périmètre. Le scan des images publiées est un contrôle distinct. Les listes et clés d'idempotence sont conservées sans pagination ni purge automatique en V1; une politique de rétention doit définir la fenêtre de rejeu avant toute suppression. Les mises à jour concurrentes d'un client suivent last-write-wins hors collision email, protégée par la base. Pas de HA, déploiement public ni garantie de sécurité absolue. Voir [guide Postman](docs/POSTMAN.md).

## Distribution GHCR
Voir [le guide des images Docker versionnées](docs/GHCR.md) : construction, scan et validation des images, publication après CI verte sur main, utilisation sans recompilation et limites de la distribution académique.
