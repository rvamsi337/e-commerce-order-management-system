# E-Commerce Order Management System
Event-driven Spring Boot microservices that process orders with Kafka and SAGA orchestration.

![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.3.5-6DB33F?logo=springboot&logoColor=white)
![Kafka](https://img.shields.io/badge/Kafka-Event_Driven-231F20?logo=apachekafka&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white)
![Redis](https://img.shields.io/badge/Redis-7-DC382D?logo=redis&logoColor=white)
![MongoDB](https://img.shields.io/badge/MongoDB-7-47A248?logo=mongodb&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)
![Spring Cloud](https://img.shields.io/badge/Spring_Cloud-2023.0.3-6DB33F?logo=spring&logoColor=white)
![Testcontainers](https://img.shields.io/badge/Testcontainers-1.20.2-2496ED?logo=docker&logoColor=white)
![Java](https://img.shields.io/badge/Java-17-007396?logo=openjdk&logoColor=white)

## Architecture Overview
```mermaid
flowchart LR
    Client --> Gateway[API Gateway]
    Gateway --> Product[Product Service]
    Gateway --> Order[Order Service]
    Gateway --> Auth[JWT Validation]
    Order --> Kafka[(Kafka)]
    Product --> ProductDb[(PostgreSQL 5432)]
    Order --> OrderDb[(PostgreSQL 5433)]
    Payment[Payment Service] --> PaymentDb[(PostgreSQL 5434)]
    Inventory[Inventory Service] --> InventoryDb[(PostgreSQL 5435)]
    Inventory --> Redis[(Redis)]
    Notification[Notification Service] --> Mongo[(MongoDB)]
    Kafka --> Payment
    Kafka --> Inventory
    Kafka --> Notification
    Kafka --> Order
```
Kafka keeps services decoupled and durable when downstream processors are unavailable. Each service owns its own database to preserve autonomy. The Order Service orchestrates the SAGA so the distributed flow and compensations remain explicit.
Eureka provides service discovery for the local stack, and `docker-compose.yml` also includes Prometheus on port `9090` and Grafana on port `3000` for monitoring.

## Key Technical Features
- **SAGA orchestration** The Order Service owns the order lifecycle, forward steps, and compensating actions.
- **Kafka topic contracts** Shared event records live in `common` so all services publish the same payloads.
- **Polyglot persistence** PostgreSQL, Redis, and MongoDB are used where each storage model fits the workload.
- **Gateway-only JWT validation** The edge service validates tokens and forwards trusted identity headers downstream.
- **Dead-letter handling** Kafka consumers use a dead-letter recoverer instead of dropping failed messages.
- **Service discovery with Eureka** Gateway routing and service registration stay dynamic in local Docker and dev runs.
- **Testcontainers integration tests** Real infrastructure can be exercised per service instead of mocked away.
- **Docker Compose local stack** Infrastructure and services can run together with one command.

## Service Breakdown
| Service | Responsibility | Database | Port |
|---|---|---|---|
| API Gateway | JWT validation and routing | None | 8080 |
| Product Service | Product catalog and CRUD | PostgreSQL | 8081 |
| Order Service | Order APIs and SAGA orchestration | PostgreSQL | 8082 |
| Payment Service | Payment processing and refund compensation | PostgreSQL | 8083 |
| Inventory Service | Stock reservation and cache invalidation | PostgreSQL + Redis | 8084 |
| Notification Service | Email and SMS event consumption | MongoDB | 8085 |

Eureka runs on port `8761` for service discovery. Prometheus and Grafana run on ports `9090` and `3000` in the Docker Compose stack for monitoring.

## SAGA Flow Diagram
```mermaid
sequenceDiagram
    participant Client
    participant Gateway
    participant Order
    participant Kafka
    participant Payment
    participant Inventory
    participant Notification

    Client->>Gateway: POST /api/orders
    Gateway->>Order: Forward with X-User-Id
    Order->>Order: Create order PENDING
    Order->>Kafka: publish ORDER_CREATED to order.events
    Kafka->>Payment: ORDER_CREATED
    Payment->>Payment: Charge payment
    alt Payment success
        Payment->>Kafka: publish PAYMENT_PROCESSED to payment.events
        Kafka->>Order: PAYMENT_PROCESSED
        Order->>Order: status PAYMENT_CONFIRMED
        Order->>Kafka: publish INVENTORY_RESERVE_REQUESTED to inventory.events
        Kafka->>Inventory: INVENTORY_RESERVE_REQUESTED
        alt Inventory success
            Inventory->>Kafka: publish INVENTORY_RESERVED to inventory.events
            Kafka->>Order: INVENTORY_RESERVED
            Order->>Order: status COMPLETED
            Order->>Kafka: publish ORDER_COMPLETED to order.events
        else Inventory failure
            Inventory->>Kafka: publish INVENTORY_RESERVATION_FAILED to inventory.events
            Kafka->>Order: INVENTORY_RESERVATION_FAILED
            Order->>Order: status CANCELLED
            Order->>Kafka: publish REFUND_PAYMENT_REQUESTED to payment.events
            Kafka->>Payment: REFUND_PAYMENT_REQUESTED
            Order->>Kafka: publish ORDER_CANCELLED to order.events
            Payment->>Kafka: publish PAYMENT_REFUNDED to payment.events
        end
    else Payment failure
        Payment->>Kafka: publish PAYMENT_FAILED to payment.events
        Kafka->>Order: PAYMENT_FAILED
        Order->>Order: status CANCELLED
        Order->>Kafka: publish ORDER_CANCELLED to order.events
    end
    Kafka->>Notification: consume order, payment, and inventory events
```

## API Reference
| Method | Endpoint | Description | Auth Required |
|---|---|---|---|
| `POST` | `/api/auth/register` | Register a demo user at the gateway stub endpoint | No |
| `POST` | `/api/auth/login` | Receive a JWT for local development | No |
| `GET` | `/api/products` | List products | No |
| `GET` | `/api/products/{id}` | Fetch a product by ID | No |
| `POST` | `/api/orders` | Create an order and start the SAGA | Yes |
| `GET` | `/api/orders/{id}` | Fetch the current order state | Yes |

## Getting Started
See [SETUP.md](./SETUP.md) for the full local workflow.
Install Java 17+, Maven 3.8+, Docker Desktop 4+, and Git.
Start the whole stack with `docker compose up --build`.

## Project Motivation and Learning Goals
I built this project to practice the mechanics that make distributed commerce systems hard: asynchronous workflows, compensating transactions, independent deployments, and eventual consistency. The goal is not to mimic a monolith with more network hops, but to separate ownership boundaries and keep failures visible.

The main learning area is orchestration under failure. A payment success followed by an inventory failure forces a refund path, status reconciliation, and observable events for downstream consumers. That flow is the reason the Order Service owns the SAGA instead of relying on hidden choreography between services.

If I extend this further, I would add Kubernetes manifests, distributed tracing with Zipkin or OpenTelemetry, and rate limiting policies at the gateway per user and per route.

## License
MIT License
