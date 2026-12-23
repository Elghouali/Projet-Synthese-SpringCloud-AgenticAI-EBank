# Architecture E-Bank V2

Les interfaces détaillées sont dans [CONTRATS.md](CONTRATS.md).

## Vue d'ensemble

```mermaid
flowchart LR
  subgraph Canaux
    A[Angular]
    T[Telegram]
  end
  KC[Keycloak]
  G[API Gateway]
  B[chatbot-service<br/>bot et assistant]
  subgraph Crédit
    C[credit-service] --> CDB[(credit-db)]
  end
  K{{Kafka<br/>ebank.credit.events.v1}}
  N[notification-service] --> NDB[(notification-db)]
  U[audit-service] --> UDB[(audit-db)]

  A -->|1 connexion OIDC + PKCE| KC
  A -->|2 dépôt REST, JWT| G -->|JWT vérifié à nouveau| C
  T <-->|a messages, long polling| B
  B -->|b jeton du client ebank-credit-channel| KC
  B -->|c outils MCP| C
  C -->|outbox, clé = référence| K
  K -->|décisions| N
  K -->|dépôts et décisions| U
  G --> N
  G --> U
  B -->|MCP lecture, client ebank-mcp| V1[customer-service<br/>ebank-service]
```

Eureka et Config Server, repris de la V1, servent à tous les microservices.

## Dépôt depuis Angular

```mermaid
sequenceDiagram
  actor Client
  participant A as Angular
  participant G as Gateway
  participant C as credit-service
  participant K as Kafka
  Client->>A: montant et durée
  A->>Client: récapitulatif
  Client->>A: confirmer
  A->>G: POST /api/credits, JWT, Idempotency-Key
  G->>C: même jeton
  C->>C: customer_id lu dans le jeton signé
  C->>C: demande + événement, une transaction
  C-->>A: 201, référence, En attente
  C->>K: CREDIT_REQUESTED
```

## Dépôt depuis Telegram

```mermaid
sequenceDiagram
  actor Client
  participant A as Angular
  participant B as Bot (chatbot-service)
  participant C as credit-service
  Client->>A: « Lier mon Telegram »
  A->>C: POST /api/telegram/link-codes (JWT)
  C-->>Client: code, 10 minutes, usage unique
  Client->>B: /lier CODE
  B->>C: MCP linkTelegramAccount
  Client->>B: /credit, montant, durée
  B->>Client: récapitulatif, Confirmer / Annuler
  Note over B: rien n'est envoyé avant « Confirmer »
  Client->>B: Confirmer
  B->>C: MCP submitCreditRequest (id Telegram, clé = brouillon)
  C->>C: client trouvé dans la table de liaison
  C-->>Client: référence
```

Le modèle d'IA est facultatif. Il peut seulement remplir un brouillon à partir d'une phrase libre. Ses propres phrases ne sont jamais envoyées au client, et la confirmation est du code Java.

## Rôle de Keycloak

| Identité | Rôle | Accès |
|---|---|---|
| Utilisateur client | `CLIENT` | Ses demandes, ses notifications, sa liaison Telegram |
| Utilisateur conseiller | `ADVISOR` | Toutes les demandes, décisions, indicateurs, audit, assistant |
| `ebank-credit-channel` (bot) | `CREDIT_CHANNEL` | Seulement `/mcp` de credit-service |
| `ebank-mcp` (assistant) | `MCP_SERVICE` | Seulement les outils de lecture de customer-service et ebank-service |
| `ebank-bots` (Discord) | `BOT_ADAPTER` | Seulement l'API de l'assistant |

La Gateway et chaque service vérifient signature, émetteur, audience et rôle. Toute route non prévue est refusée.

## Que se passe-t-il en cas de panne ?

| Panne | Comportement | Preuve |
|---|---|---|
| Kafka arrêté | Le dépôt répond 201, l'événement attend dans l'outbox | `scripts/test_credit_events.py` |
| notification-service arrêté | Il lit les événements manqués à son retour | `scripts/demo_v2.py`, étape 8 |
| Événement reçu deux fois | `event_id` unique : une notification, une ligne d'audit | `scripts/demo_v2.py`, étape 9 |
| Message illisible | Topic `ebank.credit.events.v1.DLT`, la partition continue | `scripts/test_credit_events.py` |
| credit-service redémarré | Le bot rouvre sa session MCP, le même bouton fonctionne | `scripts/test_telegram.py` |
| Demande enregistrée mais réponse perdue | Le bot garde le même brouillon et propose « Réessayer » : même référence, aucun doublon | `scripts/test_telegram.py` |
| Serveurs MCP bancaires redémarrés | L'assistant répond sans redémarrage | `scripts/test_telegram.py` |
| Modèle d'IA arrêté | Le bot propose `/credit`, qui n'utilise pas de modèle | `scripts/test_telegram.py` |

## Limites connues

- Une seule instance de credit-service publie l'outbox. Deux instances pourraient envoyer un événement deux fois ; les consommateurs l'élimineraient.
- Les événements envoyés restent dans la table outbox, sans purge.
- Les brouillons Telegram sont en mémoire : un redémarrage du chatbot les efface. Si une réponse était en attente à ce moment, le client doit vérifier « Mes demandes » avant de recommencer.
- Le bot traite les messages un par un. Un appel lent fait attendre les autres clients, au plus environ 20 secondes pour le modèle.
- Kafka a un seul nœud et communique sans chiffrement dans le réseau Docker. C'est un choix de laboratoire.
- L'audit ne dit pas quel conseiller a décidé : le contrat des événements n'a pas ce champ.
