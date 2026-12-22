# Projet E-Bank — Architecture Microservices (`net.doha`)

Application bancaire distribuée complète réalisée avec **Spring Boot 4.2**, **Spring Cloud 2026**, **Keycloak (OIDC / OAuth 2.0 JWT)**, **Spring AI / MCP (Streamable HTTP)**, **Telegram Bot**, **Apache Kafka / Kafka Streams** et **Angular**.

## Architecture

```mermaid
flowchart LR
    U[Utilisateur<br/>Client / Conseiller] --> ANG[ebank-angular<br/>:4200]
    TG[Chatbot Telegram<br/>ou /telegram/simulate] --> BOT[ebank-bot<br/>:8058 · Client MCP]

    ANG -->|OIDC Login| KC[Keycloak<br/>ebank-realm :8180]
    ANG -->|Bearer JWT| GW[gateway-service<br/>:9999]
    BOT -->|MCP Streamable HTTP| GW

    GW -->|/customers/** & /CUSTOMER-SERVICE/mcp| CS[customer-service<br/>:8056 · H2 · MCP]
    GW -->|/accounts/** & /EBANK-SERVICE/mcp| ES[ebank-service<br/>:8057 · H2 · MCP]
    GW -->|/credits/** & /CREDIT-SERVICE/mcp| CRS[credit-service<br/>:8059 · H2 · JWT · MCP]
    GW -->|/analytics/**| AS[analytics-service<br/>:8060 · Kafka Streams]
    GW -->|/telegram/** & /chat/**| BOT

    ES -->|OpenFeign + CircuitBreaker| CS
    ES -->|Publish OperationEvent| K[(Apache Kafka<br/>topic: bank-operations)]
    K -->|KStream + TimeWindows 60s| AS
    AS -->|SSE /analytics/stream| ANG
    CRS -.->|JWKS / Issuer URI| KC

    CS -.-> EUR[discovery-service<br/>Eureka :8761]
    ES -.-> EUR
    CRS -.-> EUR
    AS -.-> EUR
    GW -.-> EUR
    BOT -.-> EUR
```

### Deux parcours de dépôt de crédit
1. **Depuis Angular (`ANGULAR`)** : le client authentifié via Keycloak saisit montant & durée, récapitule, confirme → `POST /credits` via la Gateway avec JWT → `credit-service` crée la demande (`EN_ATTENTE`, référence `CR-...`).
2. **Depuis Telegram via MCP (`TELEGRAM`)** : le client génère un code d'association dans Angular (`POST /credits/telegram/link-code`), l'envoie au bot (`/lier CODE`), puis lance `/credit` → montant → durée → récapitulatif → confirmation explicite **`OUI`** → le bot appelle l'outil MCP **`submitCreditRequestFromTelegram`** exposé par `credit-service` (`/CREDIT-SERVICE/mcp` via la Gateway) et renvoie la référence. Un échange annulé ou interrompu avant `OUI` ne crée **aucune demande**.

### Extension au choix : Suivi des demandes via Telegram (MCP)
La commande **`/mesdemandes`** appelle l'outil MCP **`getMyCreditRequestsFromTelegram(chatId)`** et affiche uniquement les demandes du client associé à ce `chatId` (référence, montant, durée, canal, statut, motif).

## Modules

| Module | Port | Package | Rôle |
|---|---:|---|---|
| `discovery-service` | `8761` | `net.doha.discoveryservice` | Serveur Eureka (annuaire de services) |
| `gateway-service` | `9999` | `net.doha.gatewayservice` | API Gateway WebFlux + discovery locator MCP + CORS `http://localhost:4200` |
| `customer-service` | `8056` | `net.doha.customerservice` | Clients (H2) + outils `@McpTool` |
| `ebank-service` | `8057` | `net.doha.ebankservice` | Comptes, opérations `CREDIT`/`DEBIT` (H2, Swagger, Feign + Resilience4j), producer Kafka `bank-operations`, outils `@McpTool` |
| `credit-service` | `8059` | `net.doha.creditservice` | Demandes de crédit (H2), association Telegram, validation métier, décision irréversible, OAuth 2.0 JWT, outils `@McpTool` |
| `analytics-service` | `8060` | `net.doha.analyticsservice` | Consommation **Kafka Streams** (`TimeWindows` 60 s, state store `account-analytics-store`), API REST `/analytics` & flux SSE `/analytics/stream` |
| `ebank-bot` | `8058` | `net.doha.ebankbot` | Bot Telegram long-polling + simulateur `/telegram/simulate` + machine à états de confirmation + client MCP + Ollama |
| `ebank-angular` | `4200` | — | Frontend Angular (Keycloak OIDC, dépôt crédit, association Telegram, conseiller, tableau de bord crédit, analyse Kafka Streams temps réel) |

## Prérequis

- **Java 21** (`JAVA_HOME` pointant vers JDK 21)
- **Keycloak 26+** sur `http://localhost:8180`
- **Docker Desktop** (pour Apache Kafka via `compose.yml`)
- **Node.js `>= 22.22.3`** (ou `24.15+`) pour `ebank-angular`
- *(Optionnel)* **Token Telegram** (`TELEGRAM_BOT_TOKEN`) pour connecter un vrai bot Telegram (sinon le simulateur `POST /telegram/simulate` fonctionne sans token)
- *(Optionnel)* **Ollama** sur `http://localhost:11434` pour les questions libres dans `/chat`

## Configuration Keycloak

1. Créez le realm **`ebank-realm`**.
2. Créez le client public **`ebank-angular`** :
   - *Client authentication* : `OFF`
   - *Valid redirect URIs* : `http://localhost:4200/*`
   - *Web origins* : `http://localhost:4200`
   - *(Optionnel pour les tests `curl`)* : activez *Direct access grants*
3. Créez les rôles de realm : **`CLIENT`**, **`CONSEILLER`**.
4. Comptes de démonstration (mot de passe non temporaire) :

| Utilisateur | Mot de passe | Rôle |
|---|---|---|
| `client1` | `1234` | `CLIENT` |
| `client2` | `1234` | `CLIENT` |
| `conseiller1` | `1234` | `CONSEILLER` |

## Lancement

1. **Démarrer Keycloak** (`8180`) :
   ```bat
   bin\kc.bat start-dev --http-port=8180
   ```
2. **Démarrer Apache Kafka** (`9092`) :
   ```powershell
   docker compose up -d
   ```
3. **Compiler tous les modules Maven** :
   ```powershell
   .\mvnw.cmd compile -DskipTests
   ```
4. **Démarrer les microservices dans l'ordre** :
   ```powershell
   cd discovery-service; .\mvnw.cmd spring-boot:run
   cd customer-service;  .\mvnw.cmd spring-boot:run
   cd ebank-service;     .\mvnw.cmd spring-boot:run
   cd credit-service;    .\mvnw.cmd spring-boot:run
   cd analytics-service; .\mvnw.cmd spring-boot:run
   cd gateway-service;   .\mvnw.cmd spring-boot:run
   # Optionnel : définir $env:TELEGRAM_BOT_TOKEN="..." avant de lancer ebank-bot
   cd ebank-bot;         .\mvnw.cmd spring-boot:run
   ```
5. **Démarrer le frontend Angular** (`4200`) :
   ```powershell
   cd ebank-angular
   npm start
   ```

## Scénarios de démonstration & tests

### 1. Dépôt Angular + Telegram (MCP) pour le même client
1. Connectez-vous sur Angular (`http://localhost:4200`) avec **`client1` / `1234`** → **Mes demandes**.
2. Déposez une 1ère demande via le formulaire Angular (`50000` DH, `24` mois) → canal `ANGULAR`.
3. Dans la carte **Association Telegram (MCP)**, cliquez **Générer un code** (ex. `LINK-A1B2C3`).
4. Associez et déposez via Telegram (ou via le simulateur REST) :
   ```powershell
   # Associer
   Invoke-RestMethod -Method Post http://localhost:9999/telegram/simulate -ContentType "application/json" -Body '{"chatId":"1001","text":"/lier LINK-A1B2C3"}'
   # Test annulation avant confirmation (NE CRÉE AUCUNE DEMANDE)
   Invoke-RestMethod -Method Post http://localhost:9999/telegram/simulate -ContentType "application/json" -Body '{"chatId":"1001","text":"/credit"}'
   Invoke-RestMethod -Method Post http://localhost:9999/telegram/simulate -ContentType "application/json" -Body '{"chatId":"1001","text":"20000"}'
   Invoke-RestMethod -Method Post http://localhost:9999/telegram/simulate -ContentType "application/json" -Body '{"chatId":"1001","text":"18"}'
   Invoke-RestMethod -Method Post http://localhost:9999/telegram/simulate -ContentType "application/json" -Body '{"chatId":"1001","text":"NON"}'
   # Dépôt complet avec confirmation explicite OUI
   Invoke-RestMethod -Method Post http://localhost:9999/telegram/simulate -ContentType "application/json" -Body '{"chatId":"1001","text":"/credit"}'
   Invoke-RestMethod -Method Post http://localhost:9999/telegram/simulate -ContentType "application/json" -Body '{"chatId":"1001","text":"30000"}'
   Invoke-RestMethod -Method Post http://localhost:9999/telegram/simulate -ContentType "application/json" -Body '{"chatId":"1001","text":"36"}'
   Invoke-RestMethod -Method Post http://localhost:9999/telegram/simulate -ContentType "application/json" -Body '{"chatId":"1001","text":"OUI"}'
   ```
5. Vérifiez dans Angular (`Mes demandes`) que les **deux** demandes (`ANGULAR` et `TELEGRAM`) apparaissent pour `client1`.
6. Connectez-vous en **`conseiller1` / `1234`** → traitez la demande `TELEGRAM` avec un motif → vérifiez le **Tableau de bord** (compteurs, délai moyen, filtre dates, répartition `Angular` / `Telegram`).
7. **Extension suivi via Telegram** :
   ```powershell
   Invoke-RestMethod -Method Post http://localhost:9999/telegram/simulate -ContentType "application/json" -Body '{"chatId":"1001","text":"/mesdemandes"}'
   ```

### 2. Sécurité API (`401` / `403` / `409`)
- `GET http://localhost:9999/credits` sans token → **`401 Unauthorized`**
- `GET http://localhost:9999/credits` avec `client1` → **`403 Forbidden`**
- `GET http://localhost:9999/credits/{ref-client1}` avec `client2` → **`403 Forbidden`**
- `PUT http://localhost:9999/credits/{ref-client1}/decision` avec `client1` → **`403 Forbidden`**
- `PUT http://localhost:9999/credits/{ref-déjà-traitée}/decision` avec `conseiller1` → **`409 Conflict`**

### 3. Analyse temps réel Kafka Streams
1. Vérifiez que Kafka tourne (`docker compose up -d`).
2. Connectez-vous en **`conseiller1` / `1234`** → menu **Analyse Kafka** (`/operations-analytics`).
3. Enregistrez une opération `CREDIT` ou `DEBIT` sur un compte (ex. `ACC-001`) :
   - `ebank-service` enregistre l'opération et publie dans le topic `bank-operations`.
   - `analytics-service` agrège via Kafka Streams (fenêtre de 60 s : nb opérations, total crédits, total débits, flux net).
   - Le tableau de bord Angular se met à jour **en temps réel via SSE** (`/analytics/stream`).
