# Bank of Phokaia

[![CI](https://github.com/Kalepox/Phokaia/actions/workflows/ci.yml/badge.svg)](https://github.com/Kalepox/Phokaia/actions/workflows/ci.yml)

Bank of Phokaia is a Java 21 Spring Boot based software.

It runs on a microservice architecture with 4 main services that run on Docker containers.

Services communicate with each other by means of Kafka events.

Outside communication happens through Data Transfer Objects.

**Tech stack:** Java 21 · Spring Boot 4 · Spring Data JPA · Spring Cloud Gateway · Apache Kafka · PostgreSQL · React + TypeScript · Docker Compose · JUnit 5 · Mockito · Testcontainers · GitHub Actions

![A transfer in the web app: the account, the completed transfer and the recipient's notification](docs/screenshots/transfer-flow.png)

*A complete transfer: accepted as `PENDING`, processed asynchronously through Kafka, and updated to `COMPLETED` on the page by itself. The recipient's notification appears in section 4.*

---

## Screenshots

**Error handling.** Errors from the services (RFC 9457 `ProblemDetail`) are shown in the UI as they are, here an unknown customer code.

![Error handling](docs/screenshots/error-handling.png)

**Multiple currencies.** A customer can hold one account per currency; a transfer is only allowed between accounts with the same currency.

![Accounts in two currencies](docs/screenshots/multi-currency-accounts.png)

---

## Architecture overview

```mermaid
flowchart LR
    client([Client])
    gw[api-gateway :8080]

    subgraph AS[account-service :8081]
        AC[Controllers] --> ASV[Services] --> AR[Repositories]
        AL[Kafka listener] --> ASV
        ASV --> AP[Kafka producer]
    end
    subgraph TS[transaction-service :8082]
        TC[Controller] --> TSV[Service] --> TR[Repository]
        TSV --> TP[Kafka producer]
        TL[Kafka listener] --> TSV
    end
    subgraph NS[notification-service :8083]
        NC[Controller] --> NSV[Service] --> NR[Repository]
        NL[Kafka listener] --> NSV
    end

    adb[(account-db<br/>Postgres :5432)]
    tdb[(transaction-db<br/>Postgres :5433)]
    ndb[(notification-db<br/>Postgres :5434)]
    kafka{{Kafka :9092}}

    client -->|"REST + DTOs: /api/..."| gw
    gw -->|"/api/accounts, /api/customers"| AC
    gw -->|"/api/transactions"| TC
    gw -->|"/api/notifications"| NC
    AR --> adb
    TR --> tdb
    NR --> ndb
    TP -->|"transaction.requested"| kafka
    kafka -->|"transaction.requested"| AL
    AP -->|"transaction.completed / failed"| kafka
    kafka -->|"transaction.completed / failed"| TL
    kafka -->|"transaction.completed / failed"| NL
```

- **One entry point:** clients only talk to the API gateway on port 8080, which routes each `/api/...` path to the right service.
- **Each service owns its own database.** No service reads another service's tables.
- **REST at the edge, events inside:** clients call services over HTTP with DTOs; services talk to each other only through Kafka events.
- **Shared contract:** event records and topic names live in the `common-events` module, the only code shared between services.
- **Idempotent consumers:** Kafka delivers at least once, so every consumer ignores events it has already handled.

---

## Transfer flow

A transfer is a choreography saga: no central coordinator, each service reacts to events on its own.

```mermaid
sequenceDiagram
    actor Client
    participant GW as api-gateway
    participant TS as transaction-service
    participant K as Kafka
    participant AS as account-service
    participant NS as notification-service

    Client->>GW: POST /api/transactions/transfer
    GW->>TS: POST /transactions/transfer
    TS->>TS: save transaction as PENDING
    TS->>K: TransactionRequested
    TS-->>GW: 202 Accepted (PENDING)
    GW-->>Client: 202 Accepted (PENDING)
    K->>AS: TransactionRequested
    AS->>AS: skip if already processed, else debit + credit in one DB transaction
    AS->>K: TransactionCompleted or TransactionFailed
    K->>TS: result event
    TS->>TS: mark COMPLETED or FAILED
    K->>NS: result event
    NS->>NS: create notifications for sender and recipient
    Client->>GW: GET /api/transactions/{id}
    GW->>TS: GET /transactions/{id}
    TS-->>GW: COMPLETED or FAILED
    GW-->>Client: COMPLETED or FAILED
```

---

## Layer map

Every service follows the same layered structure. Calls only go downward.

| Layer | Responsibility | Talks to |
|---|---|---|
| **Controller** | HTTP in/out, request validation (`@Valid`), status codes | Service (via DTOs) |
| **Service** | Business logic and transaction boundaries (`@Transactional`) | Repositories, entities |
| **Repository** | Data access (Spring Data JPA) | Database |
| **Entity** | Domain model; protects its own rules | (used by service and repository) |
| **DTO** | Shape of the JSON clients send and receive | (used by controller and service) |
| **Kafka** | Producers and listeners: the event entry and exit doors | Kafka, Service |
| **Exceptions** | `GlobalExceptionHandler` turns exceptions into `ProblemDetail` responses | (cross-cutting) |

The endpoint paths below are the services' own paths. Through the gateway, add the `/api` prefix: `GET /accounts/{accountCode}` becomes `GET http://localhost:8080/api/accounts/{accountCode}`.

### api-gateway (port 8080)

Spring Cloud Gateway (Server MVC). It contains no business logic, only routing configuration in `application.properties`.

| Route | Path predicate | Forwarded to | Filter |
|---|---|---|---|
| `account-service` | `/api/accounts/**`, `/api/customers/**` | `http://localhost:8081` | `StripPrefix=1` |
| `transaction-service` | `/api/transactions/**` | `http://localhost:8082` | `StripPrefix=1` |
| `notification-service` | `/api/notifications/**` | `http://localhost:8083` | `StripPrefix=1` |

`StripPrefix=1` removes the leading `/api` before forwarding. Any path that matches no route returns 404 from the gateway.

### account-service (port 8081, database `accountdb`)

| Layer | Classes |
|---|---|
| Controller | `CustomerController`, `AccountController` |
| Service | `CustomerService`, `AccountService`, `TransferService` |
| Repository | `CustomerRepository`, `AccountRepository` (`findByHolderCustomerCode`), `ProcessedTransactionRepository` |
| Entity | `Customer`, `Account`, `ProcessedTransaction` |
| DTO | `CustomerDTO` (`CreateRequest`, `Response`), `AccountDTO` (`CreateRequest`, `MoneyRequest`, `Response`) |
| Kafka | `TransactionRequestedListener`, `AccountEventProducer`, `KafkaTopicConfig` |
| Exceptions | `CustomerNotFoundException`, `AccountNotFoundException`, `AccountAlreadyExistsException`, `InsufficientFundsException`, `CurrencyMismatchException`, `GlobalExceptionHandler` |

**Tables**

| Table | Primary key | Columns | Notes |
|---|---|---|---|
| `customers` | `customer_code` (`CUS` + 8 random digits) | `name`, `surname`, `version` | |
| `accounts` | `account_code` (currency + customer code, e.g. `TRYCUS04821937`) | `customer_id` → `customers`, `balance` `numeric(19,2)`, `currency_type`, `version` | one account per currency per customer; `@Version` for optimistic locking |
| `processed_transactions` | `transaction_id` | `processed_at` | idempotency: a transfer is applied at most once, saved in the same DB transaction as the balance changes |

**Endpoints**

| Method | Path | Result |
|---|---|---|
| POST | `/customers` | 201, new customer |
| GET | `/customers/{customerCode}` | 200 |
| POST | `/accounts` | 201, new account with balance 0 |
| GET | `/accounts/{accountCode}` | 200 |
| POST | `/accounts/{accountCode}/deposit` | 200, updated balance |
| GET | `/accounts?customerCode=...` | 200, all accounts of a customer |

### transaction-service (port 8082, database `transactiondb`)

| Layer | Classes |
|---|---|
| Controller | `TransactionController` |
| Service | `TransactionService` |
| Repository | `TransactionRepository` (`findByFromAccountCodeOrToAccountCodeOrderByCreatedAtDesc`) |
| Entity | `Transaction`, `TransactionStatus` (`PENDING`, `COMPLETED`, `FAILED`) |
| DTO | `TransactionDTO` (`TransferRequest`, `Response`) |
| Kafka | `TransactionEventProducer`, `TransactionResultListener`, `KafkaTopicConfig` |
| Exceptions | `TransactionNotFoundException`, `GlobalExceptionHandler` |

**Tables**

| Table | Primary key | Columns | Notes |
|---|---|---|---|
| `transactions` | `transaction_id` (UUID) | `from_account_code`, `to_account_code`, `amount` `numeric(19,2)`, `status`, `failure_reason`, `created_at`, `updated_at`, `version` | account codes are plain strings: accounts live in account-service's database; a finished transaction never changes status again |

**Endpoints**

| Method | Path | Result |
|---|---|---|
| POST | `/transactions/transfer` | 202 Accepted, transfer saved as `PENDING` and `TransactionRequested` published |
| GET | `/transactions/{transactionId}` | 200, current status (`PENDING`, `COMPLETED` or `FAILED` with reason) |
| GET | `/transactions?accountCode=...` | 200, transfer history of an account, newest first |

### notification-service (port 8083, database `notificationdb`)

| Layer | Classes |
|---|---|
| Controller | `NotificationController` |
| Service | `NotificationService` |
| Repository | `NotificationRepository` (`findByAccountCodeOrderByCreatedAtDesc`, `existsByTransactionId`) |
| Entity | `Notification`, `NotificationType` (`TRANSFER_SENT`, `TRANSFER_RECEIVED`, `TRANSFER_FAILED`) |
| DTO | `NotificationDTO` (`Response`) |
| Kafka | `NotificationListener` |

**Tables**

| Table | Primary key | Columns | Notes |
|---|---|---|---|
| `notifications` | `id` (generated) | `account_code`, `transaction_id`, `type`, `message`, `created_at` | unique on (`transaction_id`, `account_code`, `type`), so a duplicate event can't create duplicate notifications |

A completed transfer creates two notifications (sent and received); a failed one creates one for the sender, including the reason.

**Endpoints**

| Method | Path | Result |
|---|---|---|
| GET | `/notifications?accountCode=...` | 200, notifications of an account, newest first |

### common-events (shared library)

| Event | Topic | Producer → Consumers |
|---|---|---|
| `TransactionRequested` | `transaction.requested` | transaction-service → account-service |
| `TransactionCompleted` | `transaction.completed` | account-service → transaction-service, notification-service |
| `TransactionFailed` | `transaction.failed` | account-service → transaction-service, notification-service |

Topic names are defined once in `KafkaTopics`. The `transactionId` is the Kafka message key, so all events of one transfer stay in order. transaction-service and notification-service use separate consumer groups, so each receives every result event.

---

## Running it

### Everything in Docker (one command)

Requirements: Docker Desktop only.

```bash
docker compose up -d --build
```

The first build takes a few minutes. Then open:

| What | URL |
|---|---|
| Web app | `http://localhost:3000` |
| API gateway | `http://localhost:8080/api/...` |
| Swagger UI per service | `http://localhost:8081/swagger-ui.html` (8082, 8083 likewise) |
| Kafka UI | `http://localhost:8090` |

Stop with `docker compose down` (add `-v` to also delete the database data).

How it's packaged:

- **One multi-stage `Dockerfile` for all Java services**, selected with the `MODULE` build argument: a JDK stage builds the jar with the Maven wrapper, and a small Alpine JRE stage runs it as a non-root user.
- **The frontend** is built with Node and served by **nginx**, which also proxies `/api` to the gateway, so the browser sees a single origin and no CORS setup is needed.
- **Configuration through environment variables:** inside Docker, services reach each other by container name (`account-db`, `kafka:29092`, `account-service:8081`); `application.properties` keeps the `localhost` defaults for running outside Docker.
- **Health checks:** each service waits until its database and Kafka are healthy before it starts.

### Local development

Requirements: Java 21, Node.js, Docker Desktop.

```bash
docker compose up -d account-db transaction-db notification-db kafka kafka-ui   # infrastructure only
./mvnw -pl common-events -am install                   # once, and after changing common-events
./mvnw -pl account-service spring-boot:run             # http://localhost:8081/swagger-ui.html
./mvnw -pl transaction-service spring-boot:run         # http://localhost:8082/swagger-ui.html
./mvnw -pl notification-service spring-boot:run        # http://localhost:8083/swagger-ui.html
./mvnw -pl api-gateway spring-boot:run                 # http://localhost:8080/api/...
cd frontend && npm install && npm run dev              # http://localhost:5173 (proxies /api to the gateway)
```

Example through the gateway (use account codes you created first):

```bash
curl "http://localhost:8080/api/accounts?customerCode=CUS88855185"
curl -X POST http://localhost:8080/api/transactions/transfer \
     -H "Content-Type: application/json" \
     -d '{"fromAccountCode":"TRYCUS88855185","toAccountCode":"TRYCUS67062015","amount":2}'
```

---

## Testing

```bash
./mvnw verify          # all modules, all tests (Docker must be running for the integration tests)
```

39 tests in three layers:

| Kind | Tools | What they cover |
|---|---|---|
| **Entity unit tests** | JUnit 5, AssertJ | The domain rules: no overdraft, no transfer between currencies, a failed transfer changes neither balance, a finished transaction never changes status, the customer code format |
| **Service unit tests** | JUnit 5, Mockito | The business logic with mocked repositories: a transfer moves money or returns `TransactionFailed` with a reason; duplicate Kafka events are skipped (idempotency); result events update the transaction status; completed and failed transfers create the right notifications |
| **Integration tests** | Spring Boot Test, Testcontainers | Each service starts against a throwaway PostgreSQL and Kafka in Docker, which proves the JPA mapping, the derived queries and the Kafka configuration work against the real systems |

| Service | Tests |
|---|---|
| account-service | 21 (`AccountTest`, `CustomerTest`, `TransferServiceTest`, integration test) |
| transaction-service | 13 (`TransactionTest`, `TransactionServiceTest`, integration test) |
| notification-service | 5 (`NotificationServiceTest`, integration test) |

### Continuous integration

GitHub Actions (`.github/workflows/ci.yml`) runs on every push and pull request to `develop` and `main`, with three jobs in parallel:

| Job | Runs |
|---|---|
| Backend | `./mvnw verify`: all 39 tests, including Testcontainers (GitHub's runners have Docker); test reports are kept as an artifact |
| Frontend | `npm ci`, lint, TypeScript type check and production build |
| Docker | `docker compose build`: all five images still build |

---

## Security considerations

This is a local demo setup. It deliberately keeps security simple, and these are the gaps a production deployment would close:

| Area | In this project | In production |
|---|---|---|
| **Authentication** | None: anyone who can reach the API can move money between any accounts | OAuth2 / OpenID Connect with JWTs, checked at the API gateway, plus a check that the caller owns the sender account |
| **Kafka** | `PLAINTEXT`: unencrypted, no authentication | `SASL_SSL` (TLS + authentication), and per-topic ACLs so only transaction-service may produce to `transaction.requested` |
| **Secrets** | Demo database passwords in `docker-compose.yml` | A secrets manager (e.g. Vault or a cloud secret store), injected at runtime |
| **Exposure** | Swagger UI, Kafka UI and every service port are reachable from the host | Only the gateway is public; services, databases and Kafka stay on a private network; Swagger is disabled |

Already in place:

- **Data minimization:** events carry only account codes, amounts and a transaction id, with no names or personal data.
- **Trusted packages for JSON deserialization:** Kafka consumers only create objects from `com.phokaia.events`.
- **Validation at every edge:** request DTOs are validated, and the entities enforce their own rules again (no overdraft, no currency mismatch).
- **Containers run as a non-root user.**

---

## Known limitations

- **Dual write.** Saving to the database and publishing to Kafka are two separate steps. If a service crashes between them, the event is lost and the transfer stays `PENDING`. The standard fix is the **Transactional Outbox pattern**: write the event to an outbox table in the same database transaction, and publish it from there.
- **No timeout for `PENDING` transfers.** Nothing resolves a transfer whose result never arrives. A scheduled job could mark old `PENDING` transfers as failed, or reconcile them with account-service.
- **Polling instead of push.** The web app polls the transfer status every second. WebSockets or server-sent events would push the update instead.
- **Customer code race.** Two simultaneous sign-ups could generate the same random code. The primary key rejects the second one, so data stays correct, but that request fails; a retry on duplicate-key errors or a database sequence would remove it.
- **Single Kafka broker without a volume.** Kafka runs as one node with replication factor 1, and its messages are lost on `docker compose down`. Production would use a multi-broker cluster with persistent storage.
- **No currency conversion.** Transfers are only allowed between accounts with the same currency.
