# Pivot Banking System - Yanki Mobile Wallet Microservice (`pivot-ms-yanki`)

## Overview
Event-driven reactive mobile wallet microservice (`:8086`) enabling instant phone-to-phone payments for the **Pivot Banking System** (Phase III). Users can register a Yanki wallet **without being existing bank customers** (`DNI`, `CE`, or `PASSPORT`, plus `phoneNumber`, `imei`, and `email`), optionally link a bank **Debit Card** (charging/crediting strictly its **primary bank account** via Apache Kafka), accelerate wallet lookups with **Redis Cache-Aside**, and orchestrate settlements asynchronously with **zero outbound REST calls** to other microservices.

## Architecture, Design Patterns & Quality Gates
- **Architectural Style:** Hexagonal Architecture (Ports and Adapters) with strict separation of `domain`, `application`, and `infrastructure` layers, developed **API-First** from `src/main/resources/openapi/yanki-api.yaml`.
- **Reactive Stack:** Java 17 + Spring Boot `4.1.2` + Spring Cloud `2025.1.4` + Spring WebFlux (Netty) + **RxJava 3 (`3.1.12`)** (`Single`, `Maybe`, `Flowable`, `Completable`) + `reactor-adapter` + Reactive Spring Data MongoDB + Reactive Spring Data Redis + Spring Boot Starter Kafka + Netflix Eureka Client.
- **SOLID & Design Patterns (Zero God Classes):**
  - **Single Responsibility Principle (SRP):** Dedicated reactive use cases (`CreateYankiWalletUseCaseImpl`, `RetrieveYankiWalletUseCaseImpl`, `UpdateYankiWalletUseCaseImpl`, `DeleteYankiWalletUseCaseImpl`, `SendYankiPaymentUseCaseImpl`, `HandleYankiPaymentResultUseCaseImpl`, `RetrieveYankiPaymentUseCaseImpl`).
  - **Domain Support Separation:** `YankiWalletDomainInitializer` (uniqueness/initial state setup) and `YankiPaymentFactory` (payment aggregate creation and transaction ID generation).
  - **Decorator Pattern (OCP) for Redis Caching:** `CachedYankiWalletRepositoryAdapter` (`@Primary`) wraps `YankiWalletPersistenceAdapter` transparently, implementing Cache-Aside without modifying MongoDB persistence logic.
  - **Event-Driven Saga Pattern:** Dual-mode payment execution with idempotent Kafka settlement and compensating balance refund if a card-linked debit/credit fails in `ms-account`.
- **Code Quality & Testing:**
  - **Google Java Style (`maven-checkstyle-plugin`):** Enforced during Maven `validate` phase.
  - **Unit Testing (`JUnit 5` + `Mockito` + `RxJava 3 TestObserver` + `StepVerifier`):** AAA pattern and FIRST principles achieving **100% instruction coverage (1,760/1,760) and 97% branch coverage (82/84)** verified by **JaCoCo (`0.8.15`)** (minimum gate: 90%).

## API Endpoints (`/api/v1/yanki`)

### Yanki Wallets (`/api/v1/yanki/wallets`)

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `POST` | `/api/v1/yanki/wallets` | Register a new Yanki mobile wallet (`DNI`/`CEX`/`PASSPORT`, `phoneNumber`, `imei`, `email`, optional `initialBalance`) |
| `GET` | `/api/v1/yanki/wallets` | Retrieve all registered Yanki mobile wallets |
| `GET` | `/api/v1/yanki/wallets/{phoneNumber}` | Retrieve a Yanki wallet by phone number (Redis Cache-Aside) |
| `PUT` | `/api/v1/yanki/wallets/{phoneNumber}` | Update wallet `email`, `imei`, or `status` (`ACTIVE`, `BLOCKED`, `CLOSED`) |
| `PATCH` | `/api/v1/yanki/wallets/{phoneNumber}/link-card` | Link a bank Debit Card ID (`debitCardId`) to the wallet |
| `PATCH` | `/api/v1/yanki/wallets/{phoneNumber}/top-up` | Top up funds into an unlinked Yanki wallet balance |
| `DELETE` | `/api/v1/yanki/wallets/{phoneNumber}` | Soft delete a Yanki wallet (logical transition to `status = CLOSED`) |

### Yanki Payments (`/api/v1/yanki/payments`)

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `POST` | `/api/v1/yanki/payments` | Send a phone-to-phone payment (`202 Accepted`: instant `COMPLETED` for wallet-to-wallet, or `PENDING` Kafka Saga for card-linked) |
| `GET` | `/api/v1/yanki/payments/{transactionId}` | Query payment status (`PENDING`, `COMPLETED`, `FAILED`) and failure reason if applicable |
| `GET` | `/api/v1/yanki/payments/phone/{phoneNumber}` | Retrieve all sent and received Yanki payments for a given phone number |

## Event-Driven Saga (Apache Kafka) & Caching (Redis)
- **Zero Outbound REST Calls:** `ms-yanki` never invokes `ms-account`, `ms-transaction`, or `ms-customer` over HTTP.
- **Kafka Topics & Flow:**
  - **Wallet-to-Wallet (neither wallet linked to a debit card):** Debits sender and credits receiver wallet balances immediately, marks payment `COMPLETED`, and publishes a `COMPLETED` event to `yanki.payment.result` for `ms-transaction` ledger recording.
  - **Card-Linked (sender and/or receiver linked to a debit card):** Reserves any unlinked sender wallet balance, persists payment as `PENDING`, and publishes `YankiPaymentRequestedEvent` to `yanki.payment.requested`. `ms-account` settles strictly against each card's `primaryAccountId` and publishes `YankiPaymentResultEvent` to `yanki.payment.result`.
  - **Idempotent Settlement & Compensation:** `YankiKafkaConsumerAdapter` (group `ms-yanki-group`) delegates to `HandleYankiPaymentResultUseCaseImpl`, ignoring duplicate terminal events (`COMPLETED`/`FAILED`), crediting unlinked receiver wallets on `COMPLETED`, or refunding reserved sender wallet funds on `FAILED`.
- **Redis Cache-Aside:**
  - **Key Pattern:** `yanki:wallet:phone:{phoneNumber}`
  - **TTL:** `30` minutes (`application.yanki.cache-ttl-minutes: 30`)
  - **Serialization:** Reactive `JacksonJsonRedisSerializer` configured in `RedisConfig`, with cache refresh/eviction on wallet mutations.

## Inter-Service Communication & Observability
- **`pivot-ms-config` (`:8888`):** Fetches externalized YAML configuration at startup (`optional:configserver:${CONFIG_SERVER_URI:http://localhost:8888}`).
- **`pivot-ms-eureka` (`:8761`):** Registers service instance as `MS-YANKI` for dynamic discovery.
- **`pivot-ms-gateway` (`:8080`):** Routes external JWT-authenticated traffic to `/api/v1/yanki/**` and enforces `ROLE_ADMIN` on `DELETE` operations.
- **Observability:** Exposes Actuator health probes (`/actuator/health/liveness`, `/actuator/health/readiness`), ships structured logs via **Promtail -> Loki -> Grafana (`:3000`)**, and exposes Kafka event inspection via **Kafka UI (`:8090`)**.

## Database (Database per Service Pattern)
- **Engine:** MongoDB 7.0 (Reactive Spring Data MongoDB using derived query methods, zero `@Query`, configured via `spring.mongodb.uri`).
- **Database Name:** `db_pivot_yanki`
- **Collections:**
  - `yanki_wallets` (`YankiWalletDocument`)
  - `yanki_payments` (`YankiPaymentDocument`)

## How to Run (Local, Docker & Kubernetes)
1. Ensure MongoDB (`:27017`), Redis (`:6379`), Apache Kafka (`:9092`), `ms-config` (`:8888`), and `ms-eureka` (`:8761`) are running.
2. Run unit tests, Checkstyle validation, and generate the JaCoCo coverage report:
   ```powershell
   mvn clean test checkstyle:check jacoco:report
   ```
3. Start the microservice locally (port `8086`):
   ```powershell
   mvn spring-boot:run
   ```
4. Build and run as a Docker container (or deploy via `ENVIROMENT/k8s/05-microservices.yaml` in namespace `pivot-banking`):
   ```powershell
   docker build -t pivot/ms-yanki:1.0.0 .
   docker run -d -p 8086:8086 --name pivot-ms-yanki pivot/ms-yanki:1.0.0
   ```
