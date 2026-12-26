# Contrats E-Bank V2

Ce document fixe les interfaces partagées par les trois membres avant le développement : REST, Kafka, outils MCP et identités Keycloak. Toute modification passe par une revue commune.

## Vue d'ensemble

```mermaid
flowchart LR
  A[Angular] -->|JWT| G[Gateway]
  T[Telegram] <-->|long polling| B[chatbot-service]
  G --> C[credit-service]
  B -->|MCP, client OAuth2 dédié| C
  C --> CDB[(credit-db)]
  C -->|outbox, clé = référence| K{{Kafka}}
  K --> N[notification-service] --> NDB[(notification-db)]
  K --> U[audit-service] --> UDB[(audit-db)]
  G --> N
  G --> U
  KC[Keycloak] -.-> A & G & C & N & U & B
```

| Service | Port | Base de données | Rôle |
|---|---|---|---|
| credit-service | 8084 | credit-db | Demandes, décisions, indicateurs, liaison Telegram, outils MCP |
| notification-service | 8085 | notification-db | Notifications des décisions |
| audit-service | 8086 | audit-db | Extension choisie : journal d'audit |

Les bases et Kafka ne sont jamais publiés sur la machine hôte.

## API REST

Toutes les routes passent par la Gateway (`http://localhost:8080`) avec un jeton Bearer. Chaque service vérifie lui-même les droits : la Gateway n'est pas la seule barrière.

| Méthode et chemin | Rôle | Comportement |
|---|---|---|
| `POST /api/credits` | CLIENT | Corps `{amount, durationMonths}`, en-tête `Idempotency-Key` obligatoire. 201 et la demande au statut `PENDING` |
| `GET /api/credits` | CLIENT, ADVISOR | Client : ses demandes seulement. Conseiller : toutes. Filtres `status`, `from`, `to` ; paginé (`page`, `size`), plus récentes d'abord |
| `GET /api/credits/{reference}` | CLIENT, ADVISOR | Demande d'un autre client : **404** |
| `POST /api/credits/{reference}/decision` | ADVISOR | Corps `{decision, reason}` avec `decision` = `ACCEPTED` ou `REJECTED`. Motif obligatoire dans les deux cas. Déjà traitée : **409**, la première décision ne change jamais |
| `GET /api/credits/stats?from&to` | ADVISOR | `{pending, accepted, rejected, averageDecisionSeconds}`. Moyenne sur les demandes traitées, `null` s'il n'y en a aucune |
| `POST /api/telegram/link-codes` | CLIENT | Nouveau code à usage unique, expiration, lien direct si le nom du bot est configuré |
| `GET /api/telegram/link` | CLIENT | État de la liaison, identifiant Telegram masqué |
| `DELETE /api/telegram/link` | CLIENT | Supprime la liaison |
| `GET /api/notifications` | CLIENT | Ses notifications seulement |
| `POST /api/notifications/{id}/read` | CLIENT | Marque comme lue. Notification d'un autre client : **404** |
| `GET /api/audit/credits/{reference}` | ADVISOR | Historique dans l'ordre chronologique |

### Règles communes

- **Identité** : le client vient du claim signé `customer_id`, jamais du corps, de l'URL ou d'un message.
- **Référence** : `CR-<année>-<aléatoire>`, non devinable et unique en base.
- **Montants** : `BigDecimal` en Java, `NUMERIC(19,2)` en base, chaîne décimale en JSON (`"50000.00"`).
- **Limites**, fournies par config-service : de 1 000 à 1 000 000 MAD, de 6 à 360 mois. La même classe valide les deux canaux.
- **Période** : `from` et `to` sont des dates ISO (`2026-01-31`), **les deux jours sont inclus**, dans le fuseau `Africa/Casablanca`, sur la date de dépôt.
- **Erreurs** : corps `{"error": "..."}`, sans trace technique.

| Statut | Libellé dans l'interface |
|---|---|
| `PENDING` | En attente |
| `ACCEPTED` | Acceptée |
| `REJECTED` | Refusée |

## Événements Kafka

| Élément | Valeur |
|---|---|
| Topic | `ebank.credit.events.v1`, 3 partitions |
| Clé | Référence de la demande : les événements d'une même demande restent ordonnés |
| Messages invalides | `ebank.credit.events.v1.DLT` |
| Conservation | Sans limite de durée |
| Livraison | Au moins une fois. Les consommateurs éliminent les doublons avec `eventId` |

| Champ JSON | Type | Présence |
|---|---|---|
| `eventId` | UUID | toujours |
| `eventType` | `CREDIT_REQUESTED` ou `CREDIT_DECIDED` | toujours |
| `version` | entier, `1` | toujours |
| `occurredAt` | instant ISO-8601 UTC | toujours |
| `reference` | chaîne | toujours |
| `customerId` | entier | toujours |
| `amount` | chaîne décimale | toujours |
| `durationMonths` | entier | toujours |
| `channel` | `ANGULAR` ou `TELEGRAM` | toujours |
| `status` | `PENDING`, `ACCEPTED` ou `REJECTED` | toujours |
| `reason` | chaîne | décision seulement |
| `decidedAt` | instant ISO-8601 UTC | décision seulement |

L'événement est écrit dans une table *outbox* dans la même transaction que la demande, puis publié après le commit. Kafka arrêté ne fait donc perdre aucun événement. Les consommateurs ignorent les en-têtes de type Java. Un message illisible part dans le topic DLT et ne bloque pas sa partition.

```mermaid
sequenceDiagram
  participant S as credit-service
  participant D as credit-db
  participant K as Kafka
  participant N as notification-service
  S->>D: demande + événement (une transaction)
  S->>K: publication, clé = référence
  K-->>S: accusé de réception
  S->>D: événement marqué envoyé
  K->>N: CREDIT_DECIDED
  N->>N: event_id unique, une seule notification
```

## Outils MCP de credit-service (`/mcp`)

| Outil | Arguments | Résultat |
|---|---|---|
| `linkTelegramAccount` | `code`, `telegramUserId` | Compte lié ou refus explicite |
| `telegramLinkStatus` | `telegramUserId` | Lié : oui ou non, rien d'autre |
| `submitCreditRequest` | `telegramUserId`, `amount`, `durationMonths`, `idempotencyKey` | Référence et statut |

Aucun outil n'accepte de `customerId` : credit-service retrouve lui-même le client dans sa table de liaison.

## Keycloak

| Élément | Valeur |
|---|---|
| Nouveau rôle | `CREDIT_CHANNEL` |
| Nouveau client confidentiel | `ebank-credit-channel`, `client_credentials`, audience `ebank-api` |
| Secret | `CREDIT_CHANNEL_CLIENT_SECRET`, valeur de démonstration locale par défaut |

Seul `CREDIT_CHANNEL` atteint `/mcp` de credit-service. Le client `ebank-mcp`, utilisé par l'assistant du conseiller, n'a pas ce rôle : l'assistant ne peut donc pas déposer de crédit.

L'import Keycloak n'écrase jamais un realm existant. Après une mise à jour depuis la V1, il faut repartir d'un volume Keycloak neuf.
