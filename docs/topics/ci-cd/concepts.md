# CI/CD & Deployment Concepts for Backend Engineers

Zero-downtime deployment engineering requires coordinating continuous integration pipelines, container registries, schema migration lifecycles, and traffic routing mechanisms.

---

## 1. The Modern CI Pipeline Architecture

A resilient Continuous Integration pipeline must provide **fast, deterministic feedback** while acting as an unyielding security and quality gate:

```mermaid
flowchart LR
    subgraph FastFeedback ["Stage 1: Fast Feedback (< 3 min)"]
        Compile["Compile Java 21"] --> StaticAnalysis["Static Analysis & Linters"]
        StaticAnalysis --> UnitTests["Unit Tests (JUnit 5 / AssertJ)"]
    end

    subgraph DeepVerification ["Stage 2: Verification (< 7 min)"]
        IntegrationTests["Integration Tests<br/>(Testcontainers PostgreSQL/Kafka)"]
        ArchUnit["Architectural Rules<br/>(ArchUnit Boundaries)"]
    end

    subgraph PackagingSecurity ["Stage 3: Artifact Security (< 5 min)"]
        BuildImage["Build Container Image<br/>(Multi-Stage Spring Boot)"]
        Trivy["CVE Vulnerability Scan<br/>(Trivy / Grype)"]
        SBOM["Generate SBOM<br/>(Syft / CycloneDX)"]
        Sign["Image Signing<br/>(Cosign Keyless)"]
    end

    FastFeedback --> DeepVerification --> PackagingSecurity
```

### Static Analysis and Architectural Guardrails
- **Linters & Formatters (Spotless / Google Java Format)**: Enforce consistent formatting, eliminating subjective code style debates in code reviews.
- **Compiler-Level Bug Finders (Error Prone)**: Detects subtle concurrency bugs, null pointer dereferences, and incorrect equality comparisons during compilation.
- **Architectural Fitness Functions (ArchUnit)**: Unit tests that verify structural rules in code:
  - Controllers must not directly access repositories.
  - Domain packages must have zero dependencies on Spring Web or external infrastructure frameworks.
  - Entities must never be returned directly from REST controller endpoints.

### Supply Chain Security & Software Bill of Materials (SBOM)
- **Container Vulnerability Scanning (Trivy / Grype)**: Scans base OS packages (Alpine/Debian) and Java dependencies (Maven/Gradle transitive jars) against the National Vulnerability Database (NVD). Pipelines must fail builds on unfixed `CRITICAL` or `HIGH` CVEs.
- **Software Bill of Materials (SBOM)**: A machine-readable inventory (CycloneDX or SPDX format) detailing every third-party jar, direct dependency, and transitive dependency packaged into the release container.
- **Cryptographic Signing (Sigstore Cosign)**: Signs container image digests using OpenID Connect identities, allowing Kubernetes admission controllers (Kyverno, OPA Gatekeeper) to reject unsigned or tampered container images from running in production.

---

## 2. Zero-Downtime Database Migrations & The Expand-Contract Pattern

The single most common cause of production deployment outages in relational database architectures is executing **destructive schema migrations** while application traffic is active.

### The Dual-State Coexistence Invariant
During any zero-downtime deployment (Rolling, Blue/Green, or Canary), **both the old version ($v1$) and the new version ($v2$) of the application run simultaneously and execute queries against the exact same database**:

```text
               ┌───────────────────────────────┐
               │    Production Load Balancer   │
               └──────────────┬────────────────┘
                              │
              ┌───────────────┴───────────────┐
              ▼                               ▼
       [ App Version v1 ]             [ App Version v2 ]
      (Expects column "full_name")  (Expects "first_name", "last_name")
              │                               │
              └───────────────┬───────────────┘
                              ▼
                 [ Amazon RDS PostgreSQL ]
```

If a pipeline executes `ALTER TABLE customers DROP COLUMN full_name` before or during the deployment, running $v1$ instances immediately throw `PSQLException: column "full_name" does not exist`, corrupting transactions and generating HTTP 500 errors.

### The Expand-Contract (Parallel Change) Pattern
To evolve database schemas without downtime or rollback risk, changes must be decomposed into four distinct deployment phases:

| Phase | Deployment | Database Action | Application Code State |
|---|---|---|---|
| **1. Expand** | Release $N$ | Add new columns as **nullable** (`ALTER TABLE customers ADD COLUMN first_name VARCHAR(100)`). Install database triggers to mirror writes. | Version $v1$ continues reading/writing legacy column `full_name`. Triggers populate `first_name` and `last_name` automatically on new writes. |
| **2. Backfill** | Asynchronous Job | Run a background chunked batch job to migrate historical data from `full_name` to `first_name` and `last_name` without table locking. | No application changes. Database updates execute in small batches (e.g., 1,000 rows per transaction). |
| **3. Transition** | Release $N+1$ | Add `NOT NULL` constraints (with validation) once backfill reaches 100%. | Version $v2$ deployed: reads and writes strictly from `first_name` and `last_name`. Rollback to $v1$ remains completely safe! |
| **4. Contract** | Release $N+2$ | Drop legacy triggers and drop legacy column: `ALTER TABLE customers DROP COLUMN full_name`. | Executed weeks after Release $N+1$ when team is confident rollback to $v1$ is no longer required. |

### PostgreSQL Lock Contention and DDL Timeouts
Executing DDL operations (`ALTER TABLE`, `CREATE INDEX`) in PostgreSQL requires an `ACCESS EXCLUSIVE` lock on the target table.
- An `ACCESS EXCLUSIVE` lock blocks all reads (`SELECT`) and writes (`INSERT`, `UPDATE`, `DELETE`).
- If a long-running reporting query or payment transaction holds a lock on the table, the `ALTER TABLE` statement queues behind it, and **all subsequent client queries queue behind the ALTER statement**, quickly exhausting the HikariCP connection pool in $< 10\text{seconds}$!
- **Senior Rule:** Always set a strict `lock_timeout` in migration scripts and build indexes concurrently:
  ```sql
  SET lock_timeout = '3s';
  CREATE INDEX CONCURRENTLY idx_customers_email ON customers(email);
  ```

---

## 3. Modern Deployment Strategies

```mermaid
flowchart TD
    subgraph RollingStrategy ["Rolling Update (Incremental)"]
        R1["v1 Task"] -->|Terminated| R2["v2 Task Running"]
        R3["v1 Task"] -->|Next In Line| R4["v2 Task Provisioning"]
    end

    subgraph BlueGreenStrategy ["Blue/Green (Environment Isolation)"]
        ALB["Load Balancer"]
        Blue["Blue Target Group (v1: Active 100%)"]
        Green["Green Target Group (v2: Idle / Staging 0%)"]
        ALB -->|Instant Switch| Green
    end

    subgraph CanaryStrategy ["Progressive Canary (Metric Validation)"]
        Router["Traffic Router"]
        Prod["Stable Target Group (v1: 90% Traffic)"]
        Canary["Canary Target Group (v2: 10% Traffic)"]
        Router -->|90%| Prod
        Router -->|10%| Canary
    end
```

### 1. Rolling Update
- **Mechanism**: The container orchestrator (ECS / Kubernetes) provisions a new container ($v2$), waits for it to pass readiness probes, registers it with the load balancer, and terminates an old container ($v1$). Repeats until all instances run $v2$.
- **Pros**: Low infrastructure cost (requires only a small surge margin, e.g., 25% extra capacity).
- **Cons**: Slowest rollout; version $v1$ and $v2$ coexist in production for the entire rollout duration; rollback requires executing a reverse rolling update.

### 2. Blue/Green Deployment
- **Mechanism**: Two identical production environments exist. The **Blue** environment runs active production traffic ($v1$). The pipeline deploys $v2$ to the idle **Green** environment, executes full synthetic end-to-end smoke tests, and flips the load balancer listener to target Green.
- **Pros**: Instantaneous traffic cutover; instant one-click rollback by switching the load balancer back to Blue; zero coexistence of $v1$ and $v2$ traffic.
- **Cons**: Doubles compute infrastructure costs during deployment; requires database schema compatibility between both environments.

### 3. Progressive Canary Deployment
- **Mechanism**: Deploys $v2$ to a small subset of instances (e.g., 5% or 10% of total traffic). An automated monitoring controller (AWS CodeDeploy, Argo Rollouts, or Flagger) analyzes real-time application metrics (p99 latency, HTTP 5xx error rate, log exception count) against the baseline. If metrics remain healthy over 10 minutes, traffic increments to 25%, 50%, and finally 100%.
- **Pros**: Minimum blast radius. A critical bug or memory leak impacts only 5% of users before automated rollback triggers.
- **Cons**: Requires sophisticated telemetry, metric instrumentation, and automated traffic shaping infrastructure.

---

## 4. Automated Rollback Mechanisms & Health Gates

A deployment pipeline must never assume a deployment is successful simply because a container started or a command exited with code 0.

### Pre-Deployment and Post-Deployment Health Gates
1. **Actuator Readiness Health Probes (`/actuator/health/readiness`)**:
   - The container orchestrator polls the readiness probe. The application marks itself ready only after:
     - The Spring `ApplicationContext` is fully initialized.
     - Database connection pools (HikariCP) have validated connectivity.
     - Kafka / SQS consumer listeners are successfully bound.
2. **Synthetic Post-Deployment Smoke Tests**:
   - The CD pipeline issues automated HTTP requests against protected internal endpoints validating core end-to-end capabilities (e.g., placing a synthetic test order or reading a test entity) before promoting the deployment.
3. **Automated Rollback Triggers**:
   - If readiness probes fail within 5 minutes, or if CloudWatch / Prometheus alarms detect an error rate exceeding 1% within the canary window, the pipeline executes an automated, unattended rollback.

---

## 5. Feature Flags & Decoupling Deployment from Release

Senior engineering distinguishes between **deployment** (installing new code into production infrastructure) and **release** (making the new functionality visible and active for end users).

### The Feature Flag Lifecycle
- Feature flags (managed via Unleash, LaunchDarkly, or Spring profiles) wrap new code paths in boolean evaluation conditions:
  ```java
  if (featureFlagService.isEnabled("new-payment-gateway", user.getId())) {
      return stripeV2Client.charge(paymentRequest);
  } else {
      return legacyGatewayClient.charge(paymentRequest);
  }
  ```
- **Operational Benefits**:
  - **Dark Launching**: Deploy new features weeks ahead of marketing launch; test functionality in production using internal employee user IDs.
  - **Instant Kill Switch**: If a critical bug manifests, disabling the feature flag takes $< 1\text{second}$ without requiring a full code rollback, rebuild, or container deployment.
  - **Gradual Percentage Rollouts**: Roll out a new feature to 1% $\rightarrow$ 10% $\rightarrow$ 50% $\rightarrow$ 100% of users based on user ID hashing.
- **Senior Maintenance Invariant**: Feature flags introduce technical debt and cyclomatic complexity. Once a feature is 100% rolled out and stable in production, a cleanup ticket must be created to remove the flag and dead legacy code paths within 1–2 sprints.


## Internals

Deep dive into the internal algorithms, distributed lock contention protocols, traffic-shaping mechanics, and statistical analysis models that govern production deployments.

---

### 1. Database Schema Migration Engine Internals (Flyway vs Liquibase)

Understanding how Flyway and Liquibase execute migrations under the hood reveals why running migrations inside application startup code causes severe production race conditions.

```mermaid
sequenceDiagram
    autonumber
    participant Pod1 as Container Pod 1
    participant Pod2 as Container Pod 2
    participant DB as PostgreSQL Database
    participant Table as flyway_schema_history

    Note over Pod1,Pod2: Deploying 10 ECS tasks simultaneously with in-app Flyway migration
    Pod1->>DB: BEGIN Transaction
    Pod1->>Table: SELECT * FROM flyway_schema_history FOR UPDATE
    Note over Table: Pod 1 acquires ROW EXCLUSIVE lock on history table
    
    Pod2->>DB: BEGIN Transaction
    Pod2->>Table: SELECT * FROM flyway_schema_history FOR UPDATE
    Note over Pod2,Table: Pod 2 blocks waiting for Pod 1's lock!

    Pod1->>DB: Executes V2__expand_schema.sql (ALTER TABLE ...)
    Note over DB: DDL acquires ACCESS EXCLUSIVE lock on customers table
    Pod1->>Table: INSERT INTO flyway_schema_history (version, checksum, success)
    Pod1->>DB: COMMIT Transaction
    Note over Table: Lock released, Pod 2 unblocks

    Pod2->>Table: Re-reads history table, sees V2 already applied
    Pod2->>DB: COMMIT Transaction (No-op)
```

#### Flyway Schema History & Checksum Verification
1. **The Checksum Algorithm**:
   - For every migration script (`V1__init.sql`), Flyway calculates an internal CRC32 / SHA-256 checksum based on file content (normalizing line breaks `\r\n` to `\n`).
   - Before executing pending migrations, Flyway scans `flyway_schema_history` and re-computes the checksum of all previously executed scripts against current files in the jar.
   - If an engineer retroactively alters an already-applied migration script, Flyway throws `FlywayException: Validate failed: Migration checksum mismatch`, aborting the startup.
2. **Transactional DDL Support**:
   - **PostgreSQL**: Supports **transactional DDL**. `ALTER TABLE`, `CREATE TABLE`, and schema changes execute inside an explicit database transaction (`BEGIN ... COMMIT`). If a DDL statement fails halfway through, PostgreSQL rolls back the entire transaction, leaving the database in a clean, consistent state.
   - **MySQL / Oracle**: DDL statements trigger an **implicit commit**! If a migration script contains three `ALTER TABLE` statements and the second one fails, MySQL commits the first statement and aborts the rest. The database is left in a corrupted intermediate state requiring manual surgical repair.
3. **The Danger of In-App Migrations (`spring.flyway.enabled=true`)**:
   - When 50 autoscaled ECS tasks or EKS pods boot up simultaneously during a rolling update, all 50 instances immediately connect to PostgreSQL and contend for the `flyway_schema_history` lock.
   - If a migration statement is slow or blocked by existing read locks, the remaining 49 application instances block their main startup threads, triggering container health check timeouts and cascading pod failure storms.
   - **Senior Standard:** Disable in-app migrations in production (`spring.flyway.enabled=false`). Execute Flyway as a dedicated, standalone, pre-deployment CI/CD pipeline job.

---

### 2. Load Balancer Traffic Shaping & Connection Draining in Blue/Green Deployments

Switching 100% of live production traffic from Blue to Green requires orchestrating load balancer target weights, TCP connection draining, and HTTP keep-alive lifecycles:

```mermaid
sequenceDiagram
    autonumber
    participant Client as Web Client (HTTP Keep-Alive)
    participant ALB as Application Load Balancer
    participant Blue as Blue Target Group (v1)
    participant Green as Green Target Group (v2)

    Note over ALB: Initial State: Blue Weight = 100, Green Weight = 0
    Client->>ALB: HTTP Request 1 (Keep-Alive TCP Connection)
    ALB->>Blue: Forward to Blue (v1)
    Blue-->>Client: 200 OK

    Note over ALB: Pipeline flips weights: Blue Weight = 0, Green Weight = 100
    Client->>ALB: HTTP Request 2 (On existing Keep-Alive TCP connection)
    Note over ALB: ALB evaluates Layer 7 routing per HTTP request!<br/>Request 2 forwarded to Green despite reusing TCP connection!
    ALB->>Green: Forward to Green (v2)
    Green-->>Client: 200 OK

    Note over Blue: Blue Target Group begins Deregistration Delay (30s)
    Note over Blue: Existing in-flight requests finish, idle connections closed
```

#### Layer 7 Request Multiplexing vs Layer 4 Connection Pinning
- In an **Application Load Balancer (Layer 7)**, traffic routing rules are evaluated **per HTTP request**, not per TCP connection.
- When an ALB listener rule updates its target group weights from Blue (100%) to Green (100%), clients with existing open HTTP keep-alive TCP connections immediately have their next HTTP request routed to the Green target group.
- In contrast, a **Network Load Balancer (Layer 4)** routes at the TCP layer: existing TCP connections remain pinned to the Blue targets until the client disconnects, delaying full traffic cutover for minutes or hours if clients use long-lived HTTP connection pools.

#### The Connection Draining Phase
1. When Blue is phased out, the pipeline initiates deregistration.
2. The ALB marks Blue targets as `draining`:
   - No new HTTP requests are routed to Blue targets.
   - Any HTTP requests currently in-flight on Blue are granted up to the `deregistration_delay.timeout_seconds` to finish processing cleanly.
3. Once all in-flight requests complete or the timeout expires, the ALB terminates the TCP connections to Blue, allowing Blue compute instances to be safely terminated or scaled to zero.

---

### 3. Statistical Progressive Canary Analysis

Modern continuous delivery platforms (Argo Rollouts, Spinnaker, Flagger) automate canary promotions using statistical metric analysis rather than arbitrary human intuition:

```text
Baseline (v1) Metric Stream ────┐
                                 ▼
                     [ Statistical Test Engine ] ──► Pass: Increment Traffic (10% -> 25%)
                                 ▲                   Fail: Auto-Rollback to v1 (0%)
Canary (v2) Metric Stream ───────┘
```

#### Statistical Analysis Algorithms: Mann-Whitney U Test
Why does senior engineering avoid comparing simple arithmetic means (e.g. `Canary Error Rate > Baseline Error Rate`)?
- A single burst of network jitter or an isolated external API spike can skew average latency, causing false-positive rollbacks.
- Progressive canary engines employ **non-parametric statistical hypothesis tests** such as the **Mann-Whitney U Test** (Wilcoxon rank-sum test) or the **Kolmogorov-Smirnov Test**:
  1. The engine collects metric samples (e.g., p95 response time sampled every 10 seconds) from both the Baseline ($v1$) and Canary ($v2$) target groups over an evaluation window (e.g., 10 minutes).
  2. It formulates a null hypothesis ($H_0$): the distribution of latency in the Canary is statistically identical to the Baseline.
  3. The test ranks all pooled observations and calculates the $U$ statistic and associated $p$-value.
  4. If the $p$-value falls below a critical threshold ($\alpha = 0.05$) and the median shift indicates degradation, the engine **rejects the null hypothesis**, halts the rollout, and triggers an automated rollback.

---

### 4. GitOps Reconciliation Loop Architecture (ArgoCD)

In enterprise Kubernetes and container ecosystems, **GitOps** replaces push-based CI/CD scripts with declarative pull-based reconciliation loops:

```mermaid
flowchart TD
    subgraph GitRepo ["Git Repository (Single Source of Truth)"]
        Manifests["Target State Manifests<br/>(Helm / Kustomize: app-v2.1.0)"]
    end

    subgraph ArgoCDController ["GitOps Controller (ArgoCD)"]
        ReconcileLoop["Reconciliation Engine<br/>(Continuous Loop every 3 min)"]
        DiffEngine["Diff Engine<br/>(Git Manifests vs Kubernetes etcd)"]
    end

    subgraph ClusterState ["Live Production Cluster (Kubernetes)"]
        LiveState["Actual Running State<br/>(Pods running app-v2.0.8)"]
    end

    Manifests -->|Polls Desired State| ReconcileLoop
    LiveState -->|Reads Actual State| DiffEngine
    ReconcileLoop --> DiffEngine
    
    DiffEngine -- "Drift Detected (OutOfSync)" --> Sync["Execute Sync Waves<br/>(Apply Declarative Changes)"]
    Sync --> LiveState
```

#### The Three GitOps Invariants
1. **Declarative Desired State**: The complete infrastructure, container image version, replica count, and configuration are declared in Git. No engineer manually runs `kubectl apply` or `aws ecs update-service`.
2. **Automated Drift Detection & Self-Healing**: If a rogue engineer or accidental manual intervention modifies a running pod or service in production, the GitOps controller detects the divergence (`OutOfSync`) and automatically reconciles the live cluster back to match the Git commit.
3. **Sync Waves & Hooks**: Multi-tier deployments are orchestrated using Sync Waves (`argocd.argoproj.io/sync-wave: "1"`, `"2"`):
   - **Wave 1 (Pre-Sync)**: Execute database expand migrations.
   - **Wave 2 (Sync)**: Deploy new application pods.
   - **Wave 3 (Post-Sync)**: Run automated synthetic smoke tests.
