# E-Bank — Spring Cloud · Angular · MCP

**ENSET Mohammedia — Pr. Mohamed YOUSSFI — projet pédagogique, données fictives uniquement.**

La V1 fournit clients, comptes, Eureka, Config, Gateway, Angular et un assistant Spring AI/MCP. La **V2** ajoute un parcours de demande de crédit : dépôt depuis Angular ou Telegram, décision du conseiller, événements Kafka, notifications et journal d'audit.

| Document | Contenu |
|---|---|
| [Architecture V2](docs/v2/ARCHITECTURE.md) | Schémas des deux parcours, Keycloak, MCP, Kafka, pannes |
| [Contrats V2](docs/v2/CONTRATS.md) | REST, événements Kafka, outils MCP, rôles |

## Démarrage reproductible (Windows, Linux, macOS)

Prérequis : Git, Docker Desktop/Engine démarré avec Compose v2 supportant `--wait`, Python 3.10+ et Node.js 22 pour la validation ; accès internet lors du premier build. Ports locaux libres : 4200, 8080 à 8086, 8761, 8888, 8180 (et 8099 pour les tests Telegram). La pile complète utilise environ 5 Go de mémoire. Utiliser **localhost** et non une adresse IP ou un hôte distant.

```bash
git clone https://github.com/Elghouali/Projet-Synthese-SpringCloud-AgenticAI-EBank.git
cd Projet-Synthese-SpringCloud-AgenticAI-EBank
docker compose up --build -d --wait --wait-timeout 300
docker compose ps
```

**Mise à jour depuis la V1** : l'import Keycloak n'écrase pas un realm existant. Il faut un volume Keycloak neuf, sinon le rôle et le client de la V2 manquent. Sous Linux, remplacer `python` par `python3` si nécessaire. Les tests créent des comptes fictifs ; ne pas utiliser de données réelles. Aucune clé OpenAI ni aucun bot n'est requis pour le socle.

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
python scripts/test_credits.py
python scripts/test_credit_events.py
python scripts/test_mcp.py
cd web-client
npm run test:browser
npm run test:browser:credits
cd ..
```

Node.js 22 est requis pour cette vérification. Sur Linux, utiliser `npx playwright install --with-deps chromium` si les dépendances système manquent. Les scripts REST/MCP obtiennent les jetons utilisateur via Chromium et le véritable parcours Angular/OIDC PKCE (aucun Password Grant). Le scénario navigateur vérifie ensuite l'interface par rôle et la déconnexion. Ne jamais copier les jetons dans les logs.

## Arrêt et diagnostic

```bash
docker compose logs --tail=100 keycloak customer-service ebank-service gateway-service
docker compose down
```

Les volumes PostgreSQL et Keycloak persistent. `docker compose down -v` efface **toutes** les données de cette pile : seulement pour réinitialiser volontairement un environnement fictif. L'import du realm ne remplace pas un realm existant ; conserver les données ou effectuer une migration explicite. Pour une installation propre, utiliser des volumes neufs. Ne jamais relancer automatiquement une écriture bancaire après un timeout.

## Parcours de crédit (V2)

| Page Angular | Rôle | Usage |
|---|---|---|
| Mes demandes | client | Déposer avec récapitulatif et confirmation, suivre le statut |
| Notifications | client | Décisions reçues par Kafka, compteur de non lues |
| Lier mon Telegram | client | Code à usage unique, état du lien, suppression |
| Demandes de crédit | conseiller | Filtrer, accepter ou refuser avec un motif |
| Pilotage crédit | conseiller | Compteurs, délai moyen, filtre sur la période de dépôt |
| Journal d'audit | conseiller | Historique d'une demande par référence (extension choisie) |

![Récapitulatif avant dépôt](docs/images/v2/02-client-recapitulatif.png)
![Demandes côté conseiller](docs/images/v2/05-conseiller-demandes.png)
![Tableau de bord crédit](docs/images/v2/06-conseiller-pilotage.png)
![Notifications du client](docs/images/v2/03-client-notifications.png)
![Liaison Telegram](docs/images/v2/04-client-lier-telegram.png)
![Journal d'audit](docs/images/v2/07-conseiller-audit.png)

Captures réelles de l'application, avec des données fictives. Les captures de l'application Telegram restent à ajouter après un essai avec un vrai bot.

### Configuration de Kafka

| Élément | Valeur |
|---|---|
| Image | `apache/kafka:4.3.2`, mode KRaft, un nœud, volume `kafka-data` |
| Adresse | `kafka:9092`, réseau Docker seulement, non publiée sur la machine |
| Variable des services | `KAFKA_BOOTSTRAP_SERVERS` |
| Topic | `ebank.credit.events.v1`, 3 partitions, clé = référence de la demande |
| Messages illisibles | `ebank.credit.events.v1.DLT` |
| Groupes | `notification-service` et `audit-service`, indépendants |
| Création des topics | Par les services au démarrage ; la création automatique est désactivée |
| Conservation | Sans limite de durée, pour qu'une longue panne ne perde rien |

Voir les événements et leurs clés :

```bash
docker compose exec kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 \
  --topic ebank.credit.events.v1 --from-beginning --formatter-property print.key=true --timeout-ms 10000
```

## Assistant IA et bot Telegram

Créer `.env` depuis `.env.example`, puis démarrer avec l'extension AI :

```bash
docker compose -f docker-compose.yml -f docker-compose.ai.yml up --build -d --wait --wait-timeout 300
```

| Variable | Usage |
|---|---|
| `OPENAI_API_KEY`, `OPENAI_MODEL` | Assistant du conseiller et phrases libres du bot |
| `OPENAI_BASE_URL` | Autre fournisseur au même format. Pour Groq, partir de `.env.groq.example` |
| `TELEGRAM_BOT_TOKEN` | Jeton donné par BotFather. Vide : le bot reste éteint |
| `TELEGRAM_BOT_USERNAME` | Nom du bot sans `@`, pour le lien direct de la page Angular |

Les vraies valeurs restent hors de Git.

### Bot Telegram

1. Le client ouvre « Lier mon Telegram » dans Angular et crée un code (10 minutes, une seule utilisation).
2. Il envoie `/lier CODE` au bot, en conversation privée.
3. `/credit` demande le montant, puis la durée, et affiche un récapitulatif.
4. « Confirmer » dépose la demande et renvoie la référence. `/annuler` ou un arrêt avant ce bouton ne crée rien.

Le parcours `/credit` fonctionne sans modèle d'IA. Avec un modèle, une phrase comme « 50 000 sur 4 ans » remplit seulement le brouillon.

L'assistant du conseiller garde ses outils de lecture et n'a aucun outil de crédit. L'adaptateur [Discord](bot-adapters/README.md) reste une démonstration pour opérateurs autorisés.

## Scénarios à tester

Démonstration complète du sujet, avec un faux Telegram et un faux modèle, sur un environnement jetable :

```bash
export COMPOSE_FILE=docker-compose.yml:docker-compose.ai.yml:docker-compose.test-ai.yml
export OPENAI_API_KEY=fixture-not-a-real-secret
docker compose up --build -d --wait --wait-timeout 300
python scripts/demo_v2.py
```

Sous Windows, séparer les fichiers de `COMPOSE_FILE` par `;`. Les scripts utilisent Playwright : installer d'abord `web-client` comme indiqué plus haut.

| Script | Ce qu'il prouve |
|---|---|
| `scripts/demo_v2.py` | La démonstration du sujet, étape par étape |
| `scripts/test_credits.py` | Droits, propriété, limites, dépôts et décisions simultanés, indicateurs |
| `scripts/test_credit_events.py` | Clé Kafka, consommateur arrêté, rejeu, Kafka arrêté, message illisible |
| `scripts/test_telegram.py` | Liaison, codes refusés, confirmation, double appui, pannes, séparation des outils |
| `npm run test:browser:credits` | Parcours client et conseiller dans un vrai navigateur |
| `npm run test:browser:telegram` | Page de liaison avec le bot |

Ces scripts arrêtent et redémarrent des services : ne jamais les lancer sur un environnement partagé.

## Architecture

Le schéma complet, avec les deux parcours de dépôt, est dans [docs/v2/ARCHITECTURE.md](docs/v2/ARCHITECTURE.md).

## Validation et limites

`mvn -B clean verify` et `npm run build` depuis web-client sont les checks de compilation. La CI exécute les mêmes commandes Compose et scripts REST/MCP, plus une vérification de persistance après redémarrage. La validation du dernier commit reste requise ; la CI ne garantit pas le fonctionnement sur toutes les configurations matérielles ni la disponibilité d'API externes.

Voir [audit initial](docs/BASELINE_AUDIT.md), [règles de collaboration](CONTRIBUTING.md) et [rapport](RAPPORT_PROJET.md). Sources pédagogiques : cours ENSET, Pr. Mohamed YOUSSFI, projet de synthèse Systèmes Distribués.

## Fiabilité des écritures
Les POST de création, dépôt, retrait et virement exigent un en-tête Idempotency-Key (UUID recommandé). Une clé est liée au sujet JWT et à l'empreinte de la commande. Un rejeu identique retourne la réponse initiale ; un contenu différent retourne 409. L'écriture, l'historique et la réponse sont enregistrés dans une transaction unique. Angular conserve la clé des requêtes dont le résultat reste incertain dans la session du navigateur. Dans Postman, renseigner accessToken et générer un UUID différent pour chaque nouvelle commande. Les tests de concurrence vérifient le solde et le nombre d'opérations. Ces scénarios ont été validés sur le socle 1efb490; la dernière CI doit rester verte.
Référence : https://datatracker.ietf.org/doc/html/draft-ietf-httpapi-idempotency-key-header (Internet-Draft, non RFC ; choix local 409 pour une clé réutilisée avec un autre contenu).

### Tests complémentaires (données fictives, environnement de test uniquement)
Après installation de Chromium et démarrage du socle, depuis la racine :
```bash
python scripts/test_transfers.py
python scripts/test_resilience.py
```
Le second script arrête puis redémarre customer-service : ne jamais le lancer sur une instance partagée. Les tests vérifient la conservation des soldes, l'historique, les rejets, le rollback après échec du crédit, l'idempotence et la reprise de service. La CI simule aussi un HTTP 503 du fournisseur AI et vérifie l'isolation des opérations bancaires. Les essais avec un vrai modèle, un vrai bot Telegram et Discord restent manuels.

### Contrats V1
Les montants REST sont renvoyés comme chaînes décimales (ex. `"1150.00"`), les entrées acceptent une chaîne décimale ou un nombre JSON. Angular conserve les centimes en BigInt. La suppression physique d'un client est refusée (409 si présent, 404 absent) afin de préserver ses comptes et son identité Keycloak. Cette restriction est volontaire pour la V1; le cycle de vie distribué complet reste hors périmètre.

## Qualité et limites du socle V1
[Audit final](docs/FINAL_AUDIT_V1.md) · [Remédiation](docs/AUDIT_REMEDIATION.md) · [CI de référence (5/5)](https://github.com/Elghouali/Projet-Synthese-SpringCloud-AgenticAI-EBank/actions/runs/48331311541).
Le lockfile npm et npm ci verrouillent les dépendances. Le runtime Java est non-root. Gitleaks scanne l'historique (une exception de faux positif documentée) et Trivy les dépendances détectables; la CI de référence ne signale aucune alerte HIGH/CRITICAL dans ce périmètre. Le scan des images publiées est un contrôle distinct. Les listes et clés d'idempotence sont conservées sans pagination ni purge automatique en V1; une politique de rétention doit définir la fenêtre de rejeu avant toute suppression. Les mises à jour concurrentes d'un client suivent last-write-wins hors collision email, protégée par la base. Pas de HA, déploiement public ni garantie de sécurité absolue. Voir [guide Postman](docs/POSTMAN.md).

## Distribution GHCR
Voir [le guide des images Docker versionnées](docs/GHCR.md) : construction, scan et validation des images, publication après CI verte sur main, utilisation sans recompilation et limites de la distribution académique.
