# E-Bank

Application bancaire en microservices avec un assistant IA et un bot Telegram.

Projet de synthèse, ENSET Mohammedia, Pr. Mohamed YOUSSFI. Toutes les données sont fictives.

## Fonctionnalités

**Client**
- Consulter ses comptes et ses opérations
- Déposer une demande de crédit depuis le site ou depuis Telegram
- Suivre le statut de ses demandes
- Recevoir une notification après chaque décision

**Conseiller**
- Gérer les clients et les comptes : dépôt, retrait, virement
- Accepter ou refuser une demande de crédit, avec un motif
- Suivre les indicateurs de crédit
- Consulter l'historique d'une demande dans le journal d'audit
- Interroger les comptes avec l'assistant IA

## Technologies

| Partie | Technologies |
|---|---|
| Backend | Java 21, Spring Boot 4, Spring Cloud (Gateway, Eureka, Config) |
| Frontend | Angular 21, TypeScript |
| IA | Spring AI, MCP, modèle OpenAI ou Groq |
| Messages | Apache Kafka |
| Base de données | PostgreSQL |
| Sécurité | Keycloak, OAuth2 / OIDC, JWT |
| Déploiement | Docker Compose, GitHub Actions |

## Microservices

| Service | Rôle |
|---|---|
| `gateway-service` | Point d'entrée des API |
| `discovery-service` | Annuaire des services (Eureka) |
| `config-service` | Configuration centralisée |
| `customer-service` | Clients |
| `ebank-service` | Comptes et opérations |
| `credit-service` | Demandes de crédit |
| `notification-service` | Notifications des clients |
| `audit-service` | Journal d'audit |
| `chatbot-service` | Assistant IA et bot Telegram |
| `web-client` | Site Angular |

Les schémas sont dans [Architecture](docs/v2/ARCHITECTURE.md).

## Lancer l'application

Il faut Git et Docker avec Compose v2.

```bash
git clone https://github.com/Elghouali/Projet-Synthese-SpringCloud-AgenticAI-EBank.git
cd Projet-Synthese-SpringCloud-AgenticAI-EBank
docker compose up --build -d --wait --wait-timeout 300
```

Ouvrir ensuite http://localhost:4200.

| Compte de démonstration | Rôle | Mot de passe |
|---|---|---|
| `conseiller` | Conseiller | `EbankDemo-2026!` |
| `amina` | Client | `EbankDemo-2026!` |
| `youssef` | Client | `EbankDemo-2026!` |

**Avec l'assistant IA et Telegram** : copier `.env.example` vers `.env`, remplir les clés, puis lancer :

```bash
docker compose -f docker-compose.yml -f docker-compose.ai.yml up --build -d --wait --wait-timeout 300
```

Pour arrêter : `docker compose down`.

## Configuration de Kafka

Kafka démarre avec `docker compose` : il n'y a rien à installer ni à créer.

| Élément | Valeur |
|---|---|
| Image | `apache/kafka:4.3.2`, un nœud, mode KRaft |
| Adresse | `kafka:9092`, accessible seulement entre les conteneurs |
| Variable des services | `KAFKA_BOOTSTRAP_SERVERS` |
| Topic | `ebank.credit.events.v1`, 3 partitions |
| Clé des messages | Référence de la demande de crédit |
| Producteur | `credit-service`, après l'enregistrement en base |
| Consommateurs | `notification-service` et `audit-service`, deux groupes indépendants |
| Messages illisibles | `ebank.credit.events.v1.DLT` |

Voir les événements et leurs clés :

```bash
docker compose exec kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic ebank.credit.events.v1 --from-beginning --formatter-property print.key=true --timeout-ms 10000
```

La commande s'arrête seule après dix secondes sans message. Le `TimeoutException` affiché à la fin est normal.

## Scénarios à tester

Les scénarios 2, 3 et 4 demandent un bot Telegram configuré dans `.env`.

| N° | Scénario | Résultat attendu |
|---|---|---|
| 1 | `amina` dépose une demande dans « Mes demandes » | Référence reçue, statut « En attente » |
| 2 | `amina` crée un code dans « Lier mon Telegram », puis envoie `/lier CODE` au bot | Compte Telegram lié |
| 3 | Elle envoie `/credit`, puis `/annuler` avant de confirmer | Aucune demande créée |
| 4 | Elle envoie `/credit`, donne le montant et la durée, puis confirme | Référence reçue, demande visible dans son espace |
| 5 | `conseiller` ouvre « Demandes de crédit » et traite la demande Telegram avec un motif | Statut mis à jour chez `amina`, indicateurs à jour dans « Pilotage crédit » |
| 6 | `youssef` demande par l'API une demande d'`amina` | Refus 404 |
| 7 | `amina` appelle par l'API les indicateurs ou une décision | Refus 403 |
| 8 | Arrêter les notifications, traiter une demande, puis les redémarrer | `amina` reçoit la notification après le redémarrage |
| 9 | Rejouer le même événement Kafka | Aucune notification en double |
| 10 | `conseiller` cherche une référence dans « Journal d'audit » (extension choisie) | Dépôt et décision affichés |

Pour le scénario 8 :

```bash
docker compose stop notification-service
docker compose start notification-service
```

Le script `scripts/demo_v2.py` rejoue la démonstration du sujet avec un faux bot Telegram. Voir les [étapes dans le guide technique](docs/GUIDE_TECHNIQUE.md#scénarios-à-tester).

## Captures d'écran

### Connexion
![Connexion avec Keycloak](docs/images/v2/01-connexion-keycloak.png)

### Tableau de bord
![Tableau de bord](docs/images/v2/02-tableau-de-bord.png)

### Clients
![Gestion des clients](docs/images/v2/03-clients.png)

### Comptes et opérations
![Comptes et opérations](docs/images/v2/04-comptes-operations.png)

### Demande de crédit : vérification avant dépôt
![Récapitulatif de la demande](docs/images/v2/05-client-recapitulatif.png)

### Demande de crédit : référence reçue
![Demande enregistrée](docs/images/v2/06-client-demande-enregistree.png)

### Décision du conseiller
![Décision du conseiller](docs/images/v2/07-conseiller-decision.png)

### Indicateurs de crédit
![Indicateurs de crédit](docs/images/v2/08-conseiller-pilotage.png)

### Notifications du client
![Notifications du client](docs/images/v2/09-client-notifications.png)

### Journal d'audit
![Journal d'audit](docs/images/v2/10-conseiller-audit.png)

### Liaison avec Telegram
![Liaison avec Telegram](docs/images/v2/11-client-lier-telegram.png)

### Bot Telegram : vérification avant dépôt
![Récapitulatif dans Telegram](docs/images/v2/14-telegram-recapitulatif.png)

### Bot Telegram : référence reçue
![Référence dans Telegram](docs/images/v2/15-telegram-reference.png)

### Demande Telegram acceptée par le conseiller
![Demande Telegram acceptée](docs/images/v2/16-conseiller-demande-telegram.png)

### Assistant IA
![Assistant IA](docs/images/v2/12-assistant-ia.png)

### Services enregistrés dans Eureka
![Services dans Eureka](docs/images/v2/13-eureka-services.png)

## Documentation

- [Guide technique](docs/GUIDE_TECHNIQUE.md) : configuration, bot Telegram, tests, limites
- [Architecture](docs/v2/ARCHITECTURE.md)
- [Contrats REST, Kafka et MCP](docs/v2/CONTRATS.md)
- [Images Docker publiées](docs/GHCR.md)
- [Postman](docs/POSTMAN.md)
