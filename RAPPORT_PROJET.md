# Rapport de projet de synthèse — Systèmes Distribués et Agentic AI

**Université Hassan II — ENSET Mohammedia**  
**Enseignant :** Mohamed YOUSSFI  
**Étudiant :** Elghouali Zakariae  
**Année :** 2026–2027  
**Projet :** EBank — Spring Boot, Spring Cloud, OpenFeign, Resilience4j, MCP et Spring AI

> Ce rapport décrit la **V1**. La V2 (crédit, Kafka, notifications, audit, bot Telegram lié au client) est décrite dans [docs/v2/ARCHITECTURE.md](docs/v2/ARCHITECTURE.md). Le bot Telegram fait maintenant partie de `chatbot-service`.

## Résumé

Le projet vise à mettre en place un système bancaire pédagogique à base de microservices. Il propose la gestion des clients, des comptes et des opérations bancaires, puis une couche d'agent conversationnel basée sur Spring AI, capable de consulter les données des microservices via MCP Streamable HTTP. Les interfaces REST, Angular, Telegram et Discord montrent plusieurs points d'accès à la même plateforme.

**Statut :** socle 1efb490 validé en CI (5/5), [preuves](https://github.com/Elghouali/Projet-Synthese-SpringCloud-AgenticAI-EBank/actions/runs/48331311541). Les captures manuelles et essais des services externes restent à réaliser. Les modifications ultérieures doivent repasser la CI.

## 1. Analyse du besoin et architecture

Le sujet Google Classroom comporte **Partie 1 : backend distribué** et **Partie 2 : assistant IA / MCP / clients**. Le diagramme fourni dans le PDF du professeur (pages 2 et 6) relie le client Angular, Gateway, Customer Service, EBank Service, Discovery, Config Server, chatbot agent, LLM et Telegram. La page 7 présente spécifiquement l'intégration Chatbot–MCP–Telegram.

```mermaid
flowchart LR
 Angular -->|OIDC PKCE| Keycloak
 Angular -->|JWT| Gateway
 REST --> Gateway
 Gateway --> Customer
 Gateway --> EBank
 Gateway --> Chatbot
 EBank -->|Feign + circuit breaker| Customer
 Chatbot -->|MCP OAuth2| Customer & EBank
 Customer --> CDB[(PostgreSQL)]
 EBank --> BDB[(PostgreSQL)]
 Keycloak -.-> Gateway & Customer & EBank & Chatbot
 Chatbot --> LLM
 Telegram -->|REST JWT| Gateway
 Discord -->|REST JWT| Gateway
 Eureka -.-> Gateway & EBank & Customer & Chatbot
 Config -.-> Gateway & EBank & Customer & Chatbot
```

### Principales technologies

| Technologie | Rôle |
|---|---|
| Spring Boot / JPA / PostgreSQL / Flyway | Microservices et persistance de démonstration |
| Eureka Discovery | Découverte par nom logique des instances |
| Spring Cloud Gateway | Routage `/api` vers les microservices |
| OpenFeign | Communication REST déclarative EBank → Customer |
| Resilience4j | Isolation d'échec et circuit breaker `customerLookup` |
| Spring Cloud Config | Externalisation des paramètres |
| Spring AI | ChatClient et communication LLM |
| MCP Streamable HTTP | Publication des outils clients et comptes |
| Angular | UI clients, comptes, opérations et chatbot |
| Telegram / Discord | Adaptateurs de chatbot, à tester avec bots réels |

## 2. Partie 1 — Backend Spring Cloud

### 2.1 Customer Service

Création d'une entité `Customer(id,name,email)`, `CustomerRepository` et contrôleur REST pour lister, lire, créer, modifier un client. La suppression physique est refusée pour préserver les références inter-services. Base PostgreSQL indépendante; H2 réservé au profil de développement/test. Deux clients fictifs sont insérés au démarrage pour le scénario de démonstration.

**Preuve requise :** capture de la réponse API authentifiée dans Postman `GET /api/customers`.

### 2.2 EBank Service

`BankAccount(id, customerId, type, balance, createdAt)` avec `CURRENT` et `SAVINGS` ; endpoints de création, dépôt, retrait, transfert, historique. Les transactions JPA utilisent des verrous pessimistes (ordre déterministe) pour les virements. Une table `AccountOperation` assure un historique pédagogique. Les soldes négatifs sont rejetés.

**Preuve requise :** captures création de compte, dépôt et retrait dans Postman + lecture de l'historique. Démontrer 1000 + 200 − 50 = 1150 MAD.

### 2.3 OpenFeign

`CustomerClient` résout `customer-service` par Eureka. Au moment de la création d'un compte, EBank vérifie que le client existe. Les services restent indépendants et ne partagent pas directement leur base de données.

**Preuve requise :** réponse POST compte valide et comportement quand Customer Service est arrêté.

### 2.4 Fault Tolerance / Circuit Breaker

Un circuit breaker nommé `customerLookup` entoure l'appel Feign. Sur indisponibilité client, le service émet une erreur `503 SERVICE_UNAVAILABLE` sans inventer l'existence d'un client. Les règles `failureRateThreshold`, `slidingWindowSize` et `waitDurationInOpenState` sont dans `application.yml`.

**Preuve requise :** arrêter le service clients, faire plusieurs tentatives de création de compte et capturer l'erreur contrôlée ainsi que les logs ; relancer les clients.

### 2.5 Gateway et Discovery

`discovery-service` écoute sur 8761. `gateway-service` sur 8080 publie `/api/customers`, `/api/accounts` et `/api/chat` avec les URI `lb://...` et la découverte Eureka. Le client Angular communique uniquement avec la Gateway.

**Preuve requise :** capture interface Eureka enregistrant les services et deux requêtes Postman sur `localhost:8080`.

### 2.6 Config Server

`config-service` sur 8888 avec backend natif et ressources `config-repo`. Les autres services déclarent `optional:configserver:` dans leur `application.yml`.

**Preuve requise :** `GET http://localhost:8888/ebank-service/default` renvoyant la configuration externalisée.

## 3. Partie 2 — Agentic AI + MCP

### 3.1 Serveurs MCP Streamable HTTP

Le Customer Service expose des outils de lecture `listCustomers` et `getCustomer`. Le service EBank expose `listBankAccounts`, `getBankAccount`, `accountsForCustomer`, `getAccountOperations`. Le framework publie `/mcp` sur chaque port métier (8081/8082) via Spring AI MCP WebMVC.

**Preuve requise :** initialisation MCP + `tools/list` dans MCP Inspector, puis appel d'au moins un outil de chaque service.

### 3.2 Agent Spring AI

`chatbot-service` sur 8083 utilise un `ChatClient` et les MCP ToolCallbacks récupérés des deux serveurs. Il est configuré par une clé OpenAI **personnelle non publiée**, sous forme de variable `OPENAI_API_KEY`. L'agent répond aux demandes en langage naturel en consultant les outils plutôt qu'en inventant des données.

**Preuve requise :** réponse REST de `POST /api/chat/ask` demandant la liste des comptes et réponse utilisant les données réellement présentes.

### 3.3 Clients utilisateurs

Le client Angular présente une vue générale, un annuaire de clients, le catalogue des comptes, les opérations bancaires, l'historique et le chat. Telegram utilise Bot API en long polling et Discord utilise `discord.py`. Ces clients utilisent l'API REST du chatbot.

**Preuve requise :** captures Angular dashboard et chat. Pour Telegram/Discord, captures des conversations réelles avec le bot dans une conversation autorisée.

## 4. Sécurité et limites

1. Données fictives uniquement. Keycloak OIDC PKCE, JWT signé, issuer/audience, rôles CLIENT/ADVISOR et ownership côté services.
2. MCP en lecture seule réservé à MCP_SERVICE; chatbot conseiller/BOT_ADAPTER. Aucun outil d'écriture bancaire exposé au LLM.
3. Les bots sont réservés aux opérateurs autorisés. Aucun jeton réel dans Git; toute clé historiquement exposée hors dépôt doit être révoquée par son propriétaire.
4. PostgreSQL séparé, Flyway, BigDecimal et idempotence transactionnelle. Montants JSON décimaux sous forme de chaînes.
5. Les clients inconnus sont distingués des pannes Customer (404 / 503); les scénarios ont été vérifiés en CI.
6. Gitleaks et Trivy validés sur le socle 1efb490, dans le périmètre du scan. Une exception Gitleaks précise concerne un UUID de test synthétique. Le mode HTTP localhost et Keycloak start-dev sont réservés au laboratoire.

## 5. Plan de test et preuves à compléter

| Test | Critère d'acceptation | Résultat réel |
|---|---|---|
| Maven `clean verify` | Build et tests verts | Validé CI |
| Angular `npm run build` | Build terminé sans erreur | Validé CI Angular 21 |
| Eureka / Config | Stack prête et routes disponibles | Validé indirectement via Compose et REST; captures manuelles à faire |
| Customer REST | Création/lecture et autorisation; suppression physique refusée | Validé CI sur scénarios couverts |
| EBank REST | 1000+200−50=1150, concurrence et rollback | Validé CI |
| OpenFeign / Resilience4j | Client résolu, panne et reprise | Validé CI |
| MCP | Initialisation, liste et appel réel de chaque serveur | Validé par script |
| Spring AI REST | Aller-retour MCP et panne du fournisseur | Validé avec modèle simulé |
| Angular | Connexion OIDC, rôles, historique, montant exact | Validé CI |
| DevSecOps | Gitleaks, Trivy HIGH/CRITICAL | Validé CI dans le périmètre |
| Telegram / Discord | Message / réponse réelle | Non vérifié manuellement |

## 6. Conclusion

L'architecture sépare les responsabilités métier et l'agent IA ; Eureka et Gateway facilitent le découplage, OpenFeign fournit des appels inter-services et MCP évite de coupler le LLM aux APIs internes. Le socle est validé automatiquement. Les prochaines étapes sont la validation des dernières corrections, les captures locales, la revue, le packaging et la release; les essais des fournisseurs externes restent manuels.

## Références

- Classroom « Projet — Systèmes Distribués », 5 octobre 2026.
- Professeur Mohamed Youssfi, *Projet de synthèse Spring Boot, Spring Cloud, Agentic AI* (PDF fourni, pages 2, 6, 7).
- https://www.youtube.com/watch?v=cdFz3VemT1Q
- https://www.youtube.com/watch?v=JHvxSZTWSsY
- https://www.youtube.com/watch?v=wDheR7_2jkQ
- https://docs.spring.io/spring-ai/reference/1.1/api/mcp/mcp-client-boot-starter-docs.html
