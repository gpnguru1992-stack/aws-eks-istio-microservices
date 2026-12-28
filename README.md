# AWS EKS + Istio + Spring Boot 3.5 Production Microservices Platform

Production-grade cloud-native microservices platform designed for **Amazon EKS** with **Istio / Envoy** service mesh, **STRICT mTLS**, **Prometheus + Grafana**, **Splunk HEC** structured JSON logging, **GitHub Actions CI**, and **Harness CD** canary deployments.

## Technology Stack

| Component | Technology | Implementation in Repo |
| --- | --- | --- |
| **Cloud** | AWS | `infra/terraform/` (VPC, EKS, ECR, IRSA) + AWS Secrets Manager (`ExternalSecret`) |
| **Kubernetes** | Amazon EKS | `k8s/base/` (Namespace, Deployments, ClusterIP Services, ServiceAccounts, HPA, PDB) |
| **Container** | Docker | Multi-stage non-root Java 21 `Dockerfile` + `docker-compose.yml` for local dev |
| **Microservices** | Spring Boot 3.5.16 + Java 21 | 6 domain services + `platform-common` (virtual threads, graceful shutdown, Flyway) |
| **Service Mesh** | Istio | `k8s/istio/` (`Gateway`, `VirtualService`, `DestinationRule`, `Telemetry`) |
| **Proxy** | Envoy | Istio sidecars: L7 routing, connection pools, outlier detection, local rate limiting |
| **Security** | mTLS + Zero-Trust RBAC | `PeerAuthentication` (`STRICT` mTLS), default-deny + SPIFFE `AuthorizationPolicy`, HS256 JWT + BCrypt + refresh rotation |
| **Monitoring** | Prometheus + Grafana | Micrometer `/actuator/prometheus`, `ServiceMonitor`, `PodMonitor`, `PrometheusRule`, Grafana dashboard JSON |
| **Logging** | Splunk | Structured Logstash JSON (`logback-spring.xml`) + Fluent Bit DaemonSet -> Splunk HEC (`observability/splunk/`) |
| **Deployment** | GitHub Actions + Harness | `.github/workflows/ci-cd.yml` (Maven, Trivy, OIDC ECR push) + `.harness/pipeline-eks-canary.yaml` (Canary + Prometheus CV + rollback) |

## Microservice Design Patterns

| Pattern | Layer | Where Implemented |
| --- | --- | --- |
| **API Gateway** | Istio Ingress Gateway + Envoy | `k8s/istio/gateway-and-routing.yaml` (TLS 1.3 termination, L7 path routing, canary weights) |
| **Service Discovery & Load Balancing** | Kubernetes Services + CoreDNS + Envoy | `k8s/base/services.yaml` (`ClusterIP` DNS `http://<service>.commerce-prod.svc.cluster.local:<port>`) — no Eureka needed in EKS |
| **Circuit Breaker** | Envoy + Resilience4j (defense-in-depth) | `k8s/istio/destination-rules.yaml` (`outlierDetection`) + `order-service` `@CircuitBreaker` (`DownstreamClients.java`) |
| **Bulkhead** | Envoy + Resilience4j | `k8s/istio/destination-rules.yaml` (`connectionPool` limits) + `order-service` `@Bulkhead` (`maxConcurrentCalls`) |
| **Retry & Timeout** | Istio VirtualService + Resilience4j | `k8s/istio/gateway-and-routing.yaml` (`retries`, `timeout`) + `order-service` `@Retry` |
| **Rate Limiting** | Envoy Local Rate Limit | `k8s/istio/rate-limit-and-telemetry.yaml` (`EnvoyFilter` token bucket on `auth-service`) |
| **Zero-Trust mTLS & RBAC** | Istio Security | `k8s/istio/security-mtls-rbac.yaml` (`STRICT` mTLS + SPIFFE ServiceAccount `AuthorizationPolicy`) |
| **Database per Service** | PostgreSQL + Flyway | 6 isolated databases (`auth_db`, `product_db`, `inventory_db`, `order_db`, `payment_db`, `notification_db`) |
| **Transactional Outbox** | `order-service` | `OutboxEvent` + `OutboxRelayScheduler` atomic DB write + Kafka relay |
| **Saga + Compensation** | `order`, `inventory`, `payment`, `notification` | Kafka event choreography + stock-release compensation on failure |
| **Idempotency & Deduplication** | `order`, `inventory`, `payment`, `notification` | Customer-scoped `Idempotency-Key` + unique `order_id`/`event_id` constraints |
| **Optimistic Locking** | `inventory-service` | `@Version` on `InventoryItem` preventing concurrent overselling |
| **Cache-Aside** | `product-service` + Redis | `@Cacheable` / `@CacheEvict` on product catalog |
| **Distributed Trace & Correlation Propagation** | `platform-common` | `MeshTracingFilter` forwards `X-Correlation-Id`, W3C `traceparent`, and Envoy B3 headers into MDC & outbound HTTP calls |
| **Standardized Error Contract (RFC 7807)** | `platform-common` | `GlobalExceptionHandler` returning `ProblemDetail` with `correlationId` |

## Architecture Flow

```text
Internet -> AWS NLB -> Istio Ingress Gateway (Envoy TLS 1.3 + Rate Limit + VirtualService)
                           |
                   [STRICT mTLS + SPIFFE AuthorizationPolicy]
                           |
   +---------------+---------------+---------------+---------------+---------------+
   | auth-service  | product-svc   | inventory-svc | order-service | payment-svc   | notification-svc
   | (:8081)       | (:8082)       | (:8083)       | (:8084)       | (:8085)       | (:8086)
   | PostgreSQL    | PG + Redis    | PG + Kafka    | PG + Kafka    | PG + Kafka    | PG + Kafka
   +---------------+---------------+---------------+---------------+---------------+
                           |
   Observability: Prometheus (ServiceMonitor + Envoy PodMonitor) -> Grafana -> Harness CV
   Logging:       Structured JSON stdout -> Fluent Bit DaemonSet -> Splunk HEC
```

## Build & Run Locally

### 1. Build and Test (Java 21 + Maven)
```bash
mvn verify
```

### 2. Run Locally with Docker Compose
```bash
export JWT_SECRET="dev-local-jwt-secret-key-at-least-32-characters-long"
docker compose up -d --build
```
- **Services:** Auth `:8081`, Product `:8082`, Inventory `:8083`, Order `:8084`, Payment `:8085`, Notification `:8086`
- **Prometheus:** `http://localhost:9090`
- **Grafana:** `http://localhost:3000` (`admin` / `admin`)

## Deploy to AWS EKS

1. **Provision VPC, EKS, and ECR:**
   ```bash
   cd infra/terraform
   terraform init && terraform apply
   ```
2. **Apply Kubernetes & Istio manifests:**
   ```bash
   kubectl apply -f k8s/base/
   kubectl apply -f k8s/istio/
   kubectl apply -f observability/prometheus/eks-servicemonitor-and-alerts.yaml
   kubectl apply -f observability/splunk/fluent-bit-splunk-hec.yaml
   ```
3. **CI/CD:** Push to `main` triggers `.github/workflows/ci-cd.yml` (Maven verify, Trivy scan, ECR push) and invokes `.harness/pipeline-eks-canary.yaml` for automated 10% Istio canary rollout with Prometheus Continuous Verification and automatic rollback.
