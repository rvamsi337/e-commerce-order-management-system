# Setup

## 1. Prerequisites
Install these tools before starting.

Java 17 or newer: https://adoptium.net/
```bash
java -version
```
```text
openjdk version "17.x.x"
```

Maven 3.8 or newer: https://maven.apache.org/install.html
```bash
mvn -version
```
```text
Apache Maven 3.8.x
```

Docker Desktop 4 or newer: https://www.docker.com/products/docker-desktop/
```bash
docker --version
```
```text
Docker version 24.x.x
```

Git: https://git-scm.com/downloads
```bash
git --version
```
```text
git version 2.x.x
```

## 2. Clone and Project Structure
Clone the repository into a local workspace. After I push the repository to GitHub, replace the placeholder URL with the actual repository URL.
```bash
git clone <replace-with-the-github-repository-url-after-push>
cd ecommerce-microservices
```
```text
Cloning into 'ecommerce-microservices'...
```

Project layout:
```text
ecommerce-microservices/
├── api-gateway/          JWT validation and service routing
├── common/               Shared DTOs, event contracts, topic constants
├── inventory-service/    Stock reservation with PostgreSQL and Redis
├── notification-service/ Notification event consumer with MongoDB
├── order-service/        Order API and SAGA orchestration
├── payment-service/      Payment processing and refund handling
├── product-service/      Product catalog CRUD
├── docker-compose.yml    Local infrastructure and service stack
├── README.md             Architecture summary
└── SETUP.md              Local setup guide
```

## 3. Environment Variables
Create a local environment file that Docker Compose will load automatically.
```bash
copy .env.example .env
```
```text
        1 file(s) copied.
```
The .env file is excluded from version control via .gitignore. Never commit it.

Example `.env.example`:
```bash
JWT_SECRET=change-me-please-change-me
POSTGRES_USER=ecommerce
POSTGRES_PASSWORD=ecommerce
MONGO_INITDB_ROOT_USERNAME=ecommerce
MONGO_INITDB_ROOT_PASSWORD=ecommerce
GRAFANA_ADMIN_USER=admin
GRAFANA_ADMIN_PASSWORD=admin
```
```text
Use safe placeholder values only.
```

`JWT_SECRET` signs and validates gateway tokens. `POSTGRES_USER` and `POSTGRES_PASSWORD` configure every PostgreSQL container. `MONGO_INITDB_ROOT_USERNAME` and `MONGO_INITDB_ROOT_PASSWORD` configure MongoDB. `GRAFANA_ADMIN_USER` and `GRAFANA_ADMIN_PASSWORD` configure Grafana login.

## 4. Starting the Infrastructure
Start Kafka, databases, monitoring, and all services in one command.
```bash
docker compose up --build
```
```text
[+] Running 14/14
 ✔ Container kafka                     Started
 ✔ Container postgres-order           Started
 ✔ Container postgres-product         Started
 ✔ Container postgres-payment         Started
 ✔ Container postgres-inventory       Started
 ✔ Container redis                    Started
 ✔ Container mongodb                  Started
 ✔ Container eureka                   Started
 ✔ Container api-gateway              Started
 ✔ Container product-service          Started
 ✔ Container order-service            Started
 ✔ Container payment-service          Started
 ✔ Container inventory-service        Started
 ✔ Container notification-service     Started
```

Verify the stack:
```bash
curl http://localhost:8761
```
```text
HTML for the Eureka dashboard is returned.
```

```bash
docker exec kafka kafka-topics --bootstrap-server localhost:9092 --list
```
```text
order.events
payment.events
inventory.events
notification.events
```
These topic names match the constants in `common/src/main/java/com/ecommerce/common/constants/KafkaTopics.java`.

```bash
docker exec postgres-order psql -U ecommerce -d orderdb -c "\\dt"
```
```text
             List of relations
 public | orders | table | ecommerce
```

## 5. Running the Services
Option A runs everything in containers.
```bash
docker compose up --build
```
```text
All services start and remain attached to the terminal.
```

Option B runs a single service locally for development while infrastructure stays in Docker.
```bash
docker compose up kafka postgres-product postgres-order postgres-payment postgres-inventory redis mongodb eureka
```
```text
Infrastructure containers are up.
```

Run the API Gateway from the command line:
```bash
mvn -pl api-gateway spring-boot:run -Dspring-boot.run.profiles=local
```
```text
Started ApiGatewayApplication in ...
```

Run Product Service:
```bash
mvn -pl product-service spring-boot:run -Dspring-boot.run.profiles=local
```
```text
Started ProductServiceApplication in ...
```

Run Order Service:
```bash
mvn -pl order-service spring-boot:run -Dspring-boot.run.profiles=local
```
```text
Started OrderServiceApplication in ...
```

Run Payment Service:
```bash
mvn -pl payment-service spring-boot:run -Dspring-boot.run.profiles=local
```
```text
Started PaymentServiceApplication in ...
```

Run Inventory Service:
```bash
mvn -pl inventory-service spring-boot:run -Dspring-boot.run.profiles=local
```
```text
Started InventoryServiceApplication in ...
```

Run Notification Service:
```bash
mvn -pl notification-service spring-boot:run -Dspring-boot.run.profiles=local
```
```text
Started NotificationServiceApplication in ...
```

## 6. Verifying the Setup
Register a demo user through the gateway stub endpoint.
```bash
curl -X POST http://localhost:8080/api/auth/register -H "Content-Type: application/json" -d "{\"email\":\"demo@local.dev\",\"password\":\"password\",\"role\":\"CUSTOMER\"}"
```
```json
{"success":true,"message":"User registered","data":{"userId":"generated-user-id","email":"demo@local.dev","role":"CUSTOMER"}}
```

Log in and capture the token.
```bash
curl -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" -d "{\"email\":\"demo@local.dev\",\"password\":\"password\"}"
```
```json
{"success":true,"message":"Login successful","data":{"token":"eyJ...","userId":"generated-user-id","role":"CUSTOMER"}}
```

Create a product.
```bash
curl -X POST http://localhost:8080/api/products -H "Content-Type: application/json" -H "Authorization: Bearer eyJ..." -d "{\"name\":\"Keyboard\",\"description\":\"Mechanical keyboard\",\"price\":99.99,\"stock\":20}"
```
```json
{"success":true,"message":"Product created","data":{"id":"product-id","name":"Keyboard","stock":20}}
```

Create an order.
```bash
curl -X POST http://localhost:8080/api/orders -H "Content-Type: application/json" -H "Authorization: Bearer eyJ..." -d "{\"items\":[{\"productId\":\"product-id\",\"quantity\":1,\"unitPrice\":99.99}]}"
```
```json
{"success":true,"message":"Order created","data":{"id":"order-id","status":"PENDING"}}
```

Verify completion.
```bash
curl http://localhost:8080/api/orders/order-id -H "Authorization: Bearer eyJ..."
```
```json
{"success":true,"message":"Order fetched","data":{"id":"order-id","status":"COMPLETED"}}
```

## 7. Accessing Monitoring
Open Grafana at `http://localhost:3000` and sign in with `admin` / `admin` unless you changed the environment variables.
```bash
curl http://localhost:9090/api/v1/query --data-urlencode "query=up"
```
```json
{"status":"success","data":{"resultType":"vector","result":[...]}}
```

Import service JVM and Kafka dashboards after the first metrics scrape. Monitoring is included in the local stack even though this repository does not currently include a committed Grafana screenshot asset.

## 8. Common Issues and Fixes
| Problem | Likely Cause | Fix |
|---|---|---|
| Port already in use | Another process is bound to 8080, 8761, 5432-5435, 6379, 9092, 27017, 3000, or 9090 | Stop the conflicting process or change the published port in `docker-compose.yml` |
| Kafka connection refused on startup | Kafka is not healthy yet when a service boots | Restart the affected service after Kafka is healthy or add a startup retry |
| Service not registering with Eureka | Wrong Eureka URL or profile mismatch | Confirm `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE` points to `http://eureka:8761/eureka/` in Docker and `http://localhost:8761/eureka/` locally |
| JWT token rejected | `JWT_SECRET` differs between token issuer and validator | Ensure the gateway and `.env` use the same secret and the token is not expired |
| PostgreSQL migration failure on first run | Database credentials or schema init settings are wrong | Verify `.env`, remove the broken container volume, and restart the service |

## 9. Running Tests
Run the full test suite from the repository root.
```bash
mvn clean verify
```
```text
[INFO] BUILD SUCCESS
```

Run tests for a single service.
```bash
mvn -pl order-service test
```
```text
[INFO] Tests run: ...
[INFO] BUILD SUCCESS
```

Testcontainers requires Docker Desktop to be running before tests start.
On Windows, no manual Testcontainers setup is needed for this project. The root `pom.xml` includes a `windows-docker-desktop` Maven profile that auto-activates on Windows and sets `DOCKER_HOST=npipe:////./pipe/dockerDesktopLinuxEngine` together with `org.testcontainers.dockerclient.EnvironmentAndSystemPropertyClientProviderStrategy`.
If Docker Desktop is running, `mvn test` uses that configuration automatically. The only requirement is that Docker Desktop is using the Linux engine pipe `//./pipe/dockerDesktopLinuxEngine` rather than the legacy `//./pipe/docker_engine` pipe.
