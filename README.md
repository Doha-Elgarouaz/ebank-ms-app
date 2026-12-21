# Projet E-Bank — Architecture Microservices (`net.doha`)

Application bancaire distribuée basée sur **Spring Boot**, **Spring Cloud**, **Keycloak (OIDC / OAuth 2.0 JWT)**, **Spring AI / MCP** et **Angular**.

## Architecture

```mermaid
flowchart LR
    U[Utilisateur<br/>Client / Conseiller] --> ANG[ebank-angular<br/>:4200]
    ANG -->|OIDC Login| KC[Keycloak<br/>ebank-realm :8180]
    ANG -->|Bearer JWT| GW[gateway-service<br/>:9999]

    GW -->|/customers/**| CS[customer-service<br/>:8056 · H2 · MCP]
    GW -->|/accounts/**| ES[ebank-service<br/>:8057 · H2 · MCP]
    GW -->|/credits/**| CRS[credit-service<br/>:8059 · H2 · JWT]

    ES -->|OpenFeign + CircuitBreaker| CS
    CRS -.->|JWKS / Issuer URI| KC

    CS -.-> EUR[discovery-service<br/>Eureka :8761]
    ES -.-> EUR
    CRS -.-> EUR
    GW -.-> EUR
    BOT[ebank-bot<br/>:8058 · Ollama] -.-> EUR
    BOT -->|MCP Streamable HTTP| GW
```

## Modules

| Module | Port | Package | Rôle |
|---|---:|---|---|
| `discovery-service` | `8761` | `net.doha.discoveryservice` | Serveur Eureka (annuaire de services) |
| `gateway-service` | `9999` | `net.doha.gatewayservice` | API Gateway WebFlux + CORS `http://localhost:4200` |
| `customer-service` | `8056` | `net.doha.customerservice` | Gestion des clients (H2) + outils `@McpTool` |
| `ebank-service` | `8057` | `net.doha.ebankservice` | Gestion des comptes (H2, Swagger, OpenFeign + Resilience4j) + outils `@McpTool` |
| `credit-service` | `8059` | `net.doha.creditservice` | Demandes de crédit (H2), validation métier, décision irréversible, OAuth 2.0 JWT |
| `ebank-bot` | `8058` | `net.doha.ebankbot` | Assistant Spring AI (Ollama `llama3.2`) + client MCP |
| `ebank-angular` | `4200` | — | Frontend Angular (Keycloak OIDC, espace client, espace conseiller, tableau de bord) |

## Prérequis

- **Java 21** (`JAVA_HOME` pointant vers JDK 21)
- **Keycloak 26+** sur `http://localhost:8180` *(ou `8080` en adaptant la configuration)*
- **Node.js `>= 22.22.3`** (ou `24.15+`) pour `ebank-angular`
- *(Optionnel)* **Ollama** (`llama3.2`) sur `http://localhost:11434` pour `ebank-bot`

## Configuration Keycloak

1. Créez le realm **`ebank-realm`**.
2. Créez le client public **`ebank-angular`** :
   - *Client authentication* : `OFF`
   - *Valid redirect URIs* : `http://localhost:4200/*`
   - *Web origins* : `http://localhost:4200`
   - *(Optionnel pour les tests `curl`)* : activez *Direct access grants*
3. Créez les rôles de realm : **`CLIENT`**, **`CONSEILLER`**.
4. Créez les utilisateurs de démonstration (mot de passe non temporaire) :

| Utilisateur | Mot de passe | Rôle |
|---|---|---|
| `client1` | `1234` | `CLIENT` |
| `client2` | `1234` | `CLIENT` |
| `conseiller1` | `1234` | `CONSEILLER` |

## Lancement

1. **Démarrer Keycloak** sur le port `8180` :
   ```bat
   bin\kc.bat start-dev --http-port=8180
   ```
2. **Compiler l'ensemble des modules Maven** :
   ```powershell
   .\mvnw.cmd compile -DskipTests
   ```
3. **Démarrer les microservices dans l'ordre** (chacun dans son terminal) :
   ```powershell
   cd discovery-service; .\mvnw.cmd spring-boot:run
   cd customer-service;  .\mvnw.cmd spring-boot:run
   cd ebank-service;     .\mvnw.cmd spring-boot:run
   cd credit-service;    .\mvnw.cmd spring-boot:run
   cd gateway-service;   .\mvnw.cmd spring-boot:run
   ```
4. **Démarrer le frontend Angular** :
   ```powershell
   cd ebank-angular
   npm start
   ```

## URLs utiles

- **Application Angular** : http://localhost:4200
- **Eureka Dashboard** : http://localhost:8761
- **Keycloak Admin** : http://localhost:8180
- **Clients via Gateway** : http://localhost:9999/customers
- **Comptes via Gateway** : http://localhost:9999/accounts
- **Compte 1 + Client (Feign)** : http://localhost:9999/accounts/1
- **Swagger UI (`ebank-service`)** : http://localhost:8057/swagger-ui/index.html
- **Console H2 (`ebank-service`)** : http://localhost:8057/h2-console (`jdbc:h2:mem:ebank-db`)

## Scénarios de test

### 1. Microservices & résilience
- Vérifier dans Eureka que `CUSTOMER-SERVICE`, `EBANK-SERVICE`, `CREDIT-SERVICE` et `GATEWAY-SERVICE` sont `UP`.
- Ouvrir `http://localhost:9999/accounts/1` : l'objet `customer` est récupéré via OpenFeign.
- Arrêter `customer-service` et recharger : le CircuitBreaker retourne `NoName` / `NoEmail`.

### 2. Parcours crédit dans Angular
- Connectez-vous en **`client1` / `1234`** → **Mes demandes** → saisissez un montant (`1 000` à `1 000 000` DH) et une durée (`6` à `300` mois) → confirmez → une référence `CR-...` et le statut `EN_ATTENTE` s'affichent.
- Connectez-vous en **`conseiller1` / `1234`** → **Demandes à traiter** → essayez sans motif (bloqué) → acceptez ou refusez **avec un motif**.
- Ouvrez **Tableau de bord** : vérifiez les compteurs (`En attente`, `Acceptées`, `Refusées`), la répartition par canal, le délai moyen de décision et le filtre par dates (actualisation toutes les 10 s).
- Reconnectez-vous en `client1` : le nouveau statut et le motif apparaissent.

### 3. Contrôles de sécurité API (`401` / `403` / `409`)
- `GET http://localhost:9999/credits` sans jeton → **`401 Unauthorized`**
- `GET http://localhost:9999/credits` avec `client1` → **`403 Forbidden`**
- `GET http://localhost:9999/credits/{ref-client1}` avec `client2` → **`403 Forbidden`**
- `PUT http://localhost:9999/credits/{ref-client1}/decision` avec `client1` → **`403 Forbidden`**
- `PUT http://localhost:9999/credits/{ref-déjà-traitée}/decision` avec `conseiller1` → **`409 Conflict`**

## État d'avancement & prochaines étapes

- **Réalisé** : Eureka, API Gateway + CORS, `customer-service` & `ebank-service` (Feign + CircuitBreaker + MCP), `credit-service` (H2 + règles métier + OAuth 2.0 JWT), `ebank-angular` (OIDC + espaces client/conseiller + tableau de bord), `ebank-bot` (clients/comptes via MCP).
- **À compléter** : dépôt de crédit via chatbot **Telegram + MCP** avec confirmation explicite, microservice d'analyse temps réel **Kafka / Kafka Streams**, et extension au choix (notifications / suivi Telegram / observabilité).
