# AWS Architecture Concepts for Backend Engineers

Production backend engineering on AWS requires understanding how cloud infrastructure, managed services, networking boundaries, and security primitives integrate with modern Spring Boot applications.

For AWS Certified Data Engineer – Associate preparation, see [AWS Data Engineering for DEA-C01](data-engineering.md) for an end-to-end pipeline, worked service choices, and exam-domain practice.

## AWS certification study guides

| Exam | Focus |
|---|---|
| [Data Engineer Associate (DEA-C01)](data-engineering.md) | Data ingestion, storage, operations, and governance |
| [Solutions Architect Associate (SAA-C03)](solutions-architect-associate.md) | Secure, resilient, performant, and cost-aware cloud architecture |
| [AI Practitioner (AIF-C01)](ai-practitioner.md) | AI and ML foundations, foundation models, and responsible use |
| [AI Business Strategist (AIB-C01)](ai-business-strategist.md) | Business cases, governance, readiness, and adoption |
| [Generative AI Developer Professional (AIP-C01)](generative-ai-developer.md) | Production model integration, RAG, safety, and evaluation |

---

## 1. Compute Paradigms: ECS vs EKS vs Lambda

Modern Java backend services on AWS predominantly deploy onto one of three compute abstractions, each offering distinct operational tradeoffs:

| Dimension | Amazon ECS (Fargate) | Amazon EKS (Kubernetes) | AWS Lambda (Serverless) |
|---|---|---|---|
| **Operational Overhead** | **Low**. AWS manages container orchestration, scheduling, and host patching. | **High**. Requires managing K8s versions, ingress controllers, CNI, CSI, and add-ons. | **Minimal**. Zero infrastructure management; event-driven execution. |
| **Java Startup / Cold Start** | $30-60\text{s}$ container provisioning; warm JVM runtime without cold-start jitter. | $30-60\text{s}$ pod scheduling; warm JVM runtime without cold-start jitter. | Traditional JVM: $2-8\text{s}$ cold start. Reduced to $< 200\text{ms}$ with **AWS Lambda SnapStart**. |
| **Concurrency Model** | Multi-threaded container process handling hundreds of concurrent HTTP requests. | Multi-threaded container process handling hundreds of concurrent HTTP requests. | Single concurrent request per execution environment instance; scales horizontally by spinning up instances. |
| **Cost Profile** | Predictable per-second vCPU and memory allocation; ideal for steady-state workloads. | Higher baseline cost (control plane fee \$0.10/hr + node instances); optimal for multi-tenant microservices. | Pay per execution millisecond; cost-effective for bursty, intermittent, or asynchronous background tasks. |
| **Ecosystem & Tooling** | Deep AWS native integration (Task definitions, CloudWatch, Secrets Manager, ALB). | Cloud-agnostic Kubernetes manifests, Helm charts, GitOps (ArgoCD), and K8s operators. | AWS SAM, Serverless Framework, CDK, EventBridge triggers, SQS/SNS integrations. |

### AWS Lambda SnapStart for Java
Traditional Java runtimes on AWS Lambda suffered from notorious cold-start latencies ($2\text{s} - 8\text{s}$) due to JVM initialization, classloading, JIT tiered compilation, and Spring ApplicationContext initialization. 

**AWS Lambda SnapStart** (powered by Firecracker and Coordinated Restore at Checkpoint / CRaC) solves this:
1. When a function version is published, Lambda initializes the execution environment, loads classes, and runs Spring Boot startup hooks.
2. Lambda takes a snapshot of the memory and disk state of the initialized environment and encrypts/caches it in a multi-tier cache.
3. Upon subsequent function invocations requiring a new execution environment, Lambda restores the snapshot in $< 200\text{ms}$ rather than re-executing cold initialization.
4. **Senior Invariant:** Snapshots capture memory state. Developers must ensure uniqueness (re-seeding secure random generators like `java.security.SecureRandom`) and avoid capturing ephemeral credentials or open socket connections in snapshots via CRaC lifecycle hooks (`beforeCheckpoint` and `afterRestore`).

---

## 2. Storage & Database Resiliency: RDS vs Aurora

### Amazon RDS PostgreSQL
Amazon RDS automates provisioning, patching, backup retention, and storage autoscaling for relational databases.

- **Single-AZ**: The database instance runs on a single EC2 host with an Amazon EBS volume in one Availability Zone. If the host hardware fails or the AZ experiences an outage, RDS must spin up a replacement host and reattach EBS storage ($15-35\text{min}$ MTTR).
- **Multi-AZ Instance Deployment**: RDS provisions and maintains a synchronous standby replica in a distinct Availability Zone within the same AWS Region. Transactions are physically written to both the primary and standby storage before committing ($RPO = 0$). In the event of primary hardware failure, AZ network partition, or OS maintenance, RDS automatically fails over the database DNS endpoint to the standby in $60-120\text{seconds}$ without manual intervention.
- **Read Replicas**: Asynchronous PostgreSQL streaming replicas configured across the same or different regions to offload read-heavy reporting queries. Read replicas incur replication lag ($10\text{ms}-2000\text{ms}$) and must not be used for read-your-own-writes transactional flows.

### Amazon Aurora PostgreSQL
Aurora redesigns the relational storage engine specifically for cloud architectures:
- **Distributed Storage Architecture**: Aurora decouples compute from storage. Database storage is distributed across a shared storage fleet spanning 3 Availability Zones, maintaining 6 copies of all data blocks (2 copies per AZ).
- **Quorum Writes & Self-Healing**: Aurora requires a write quorum of 4 out of 6 nodes to acknowledge a write, and a read quorum of 3 out of 6 nodes. If an entire AZ fails plus one additional node in another AZ, Aurora maintains write availability without data loss.
- **Near-Instant Crash Recovery**: Unlike standard PostgreSQL which replays transaction log WAL records on crash recovery (taking minutes to hours), Aurora processes redo log records asynchronously on the storage layer, allowing compute instances to restart in $< 30\text{seconds}$.
- **Aurora Serverless v2**: Dynamically scales database capacity in fine-grained Aurora Capacity Units (ACUs, increments of 0.5 ACU = 1GB RAM) in fractions of a second without dropping active connections.

### Database Connection Scaling with Amazon RDS Proxy
Spring Boot applications deploying across autoscaled ECS/EKS clusters or thousands of concurrent Lambda functions can easily exhaust PostgreSQL max connections (`max_connections = 100 - 500`).
- **Amazon RDS Proxy** sits between backend microservices and RDS/Aurora.
- It pools and shares established database connections, multiplexing transactions across fewer database connections.
- It reduces failover recovery time by up to 66% for Aurora and Multi-AZ databases by preserving client connections while re-routing internal connections to the new primary.
- Integrates natively with AWS Secrets Manager for IAM database authentication and automated password rotation.

---

## 3. Security, Identity, and Access Management (IAM)

Security in AWS follows the **Principle of Least Privilege**: every identity (user, service, container) must receive only the minimum permissions necessary to execute its intended function.

### Identity-Based vs Resource-Based Policies
- **Identity-Based Policies**: JSON permission documents attached directly to IAM Users, Groups, or Roles specifying what actions the identity can perform on which resources.
- **Resource-Based Policies**: JSON permission documents attached directly to AWS resources (such as Amazon S3 Bucket Policies, Amazon SQS Queue Policies, AWS KMS Key Policies, and AWS Secrets Manager Secret Policies). Resource policies specify *who* (which IAM Principals) can access the resource and under what conditions.

### ECS Task Role vs Task Execution Role
A common source of confusion in container deployments:

```mermaid
flowchart LR
    subgraph ECSInfrastructure ["ECS Infrastructure Plane"]
        Agent["Amazon ECS Container Agent"]
        TaskExecRole["ECS Task Execution Role<br/>(Infrastructure Permissions)"]
        Agent -->|Assumes| TaskExecRole
        TaskExecRole -->|Pulls Image| ECR["Amazon ECR"]
        TaskExecRole -->|Sends Logs| CW["CloudWatch Logs"]
        TaskExecRole -->|Fetches Secrets| SecMgr["AWS Secrets Manager"]
        TaskExecRole -->|Decrypts Secret Key| KMS["AWS KMS"]
    end

    subgraph ContainerRuntime ["Container Application Plane"]
        App["Spring Boot 3.5 Process<br/>(Java Application)"]
        TaskRole["ECS Task Role<br/>(Application Domain Permissions)"]
        App -->|Assumes via AWS SDK v2| TaskRole
        TaskRole -->|Reads/Writes Objects| S3["Amazon S3"]
        TaskRole -->|Polls/Deletes Messages| SQS["Amazon SQS"]
        TaskRole -->|Performs Encrypt/Decrypt| AppKMS["KMS App Key"]
    end
```

- **Task Execution Role (`executionRoleArn`)**: Used by the AWS ECS container infrastructure agent *before* the application container starts. Grants permissions to: pull container images from private Amazon ECR repositories, create CloudWatch log streams (`awslogs`), and retrieve secret parameters from AWS Secrets Manager / SSM Parameter Store.
- **Task Role (`taskRoleArn`)**: Used by the Java / Spring Boot application code running *inside* the container via the AWS SDK v2 default credential provider chain. Grants application-specific domain permissions: querying DynamoDB, publishing to SQS, writing to S3 buckets, or invoking downstream microservices.

### IAM Roles for Service Accounts (IRSA) on Amazon EKS
In Kubernetes environments, running pods should never inherit the IAM role of the underlying EC2 worker node (which would violate tenant isolation). 
- **IRSA** uses OpenID Connect (OIDC) identity federation between the EKS Kubernetes cluster and AWS IAM.
- When an EKS pod specifies a Kubernetes `ServiceAccount` annotated with `eks.amazonaws.com/role-arn`, the EKS Pod Identity Webhook injects an OIDC JSON Web Token (JWT) and sets `AWS_WEB_IDENTITY_TOKEN_FILE` inside the container.
- The AWS SDK v2 automatically exchanges this Kubernetes OIDC token with AWS STS (`AssumeRoleWithWebIdentity`) to obtain temporary 1-hour AWS credentials.

### Envelope Encryption with AWS KMS
Storing sensitive data requires cryptographic isolation:
1. When encrypting a record or file, the application invokes `kms:GenerateDataKey` specifying a Customer Managed Key (CMK) ARN.
2. KMS generates a 256-bit plaintext Data Encryption Key (DEK) alongside a ciphertext copy of the DEK encrypted under the CMK.
3. The application encrypts the customer data locally using AES-GCM-256 with the plaintext DEK, zeroes out the plaintext DEK from memory, and stores the encrypted data alongside the encrypted DEK.
4. When reading data, the application sends the encrypted DEK to `kms:Decrypt`. KMS returns the plaintext DEK, provided the caller's IAM role satisfies the key policy and encryption context constraints.

---

## 4. Asynchronous Messaging: SQS vs SNS vs EventBridge

```mermaid
flowchart LR
    subgraph FanoutPattern ["Decoupled Fan-Out Architecture"]
        Publisher["Order Service<br/>(Spring Boot)"]
        SNS["Amazon SNS Topic<br/>(order-events.fifo)"]
        
        SQS_Billing["Amazon SQS Queue<br/>(billing-service.fifo)"]
        SQS_Inventory["Amazon SQS Queue<br/>(inventory-service.fifo)"]
        SQS_Shipping["Amazon SQS Queue<br/>(shipping-service.fifo)"]
        
        Consumer_Billing["Billing Service"]
        Consumer_Inventory["Inventory Service"]
        Consumer_Shipping["Shipping Service"]
    end

    Publisher -->|Publish Event| SNS
    SNS -->|Fan-Out Subscription| SQS_Billing
    SNS -->|Fan-Out Subscription| SQS_Inventory
    SNS -->|Fan-Out Subscription| SQS_Shipping

    SQS_Billing --> Consumer_Billing
    SQS_Inventory --> Consumer_Inventory
    SQS_Shipping --> Consumer_Shipping
```

| Service | Architecture | Ordering & Deduplication | Filtering & Routing | Typical Use Case |
|---|---|---|---|---|
| **Amazon SQS** | Point-to-Point Queue | Standard: Best-effort ordering.<br/>FIFO: Strict ordering per `MessageGroupId`. | Pull-based consumers poll messages; visibility timeouts prevent duplicate processing. | Work queues, decoupling producer/consumer processing rates, backpressure buffer. |
| **Amazon SNS** | Pub/Sub Topic | Standard: High throughput.<br/>FIFO: Strict ordering across fanout. | Topic subscription filter policies evaluate message attributes to selectively push. | 1-to-many fanout pattern to multiple distinct microservice SQS queues. |
| **Amazon EventBridge** | Event Bus | Standard ordering; asynchronous routing to $>20$ AWS target services. | Advanced content-based pattern matching filtering on JSON payload attributes. | Choreographed enterprise event mesh, SaaS integrations (Datadog, Zendesk, Auth0). |

### SQS Invariants: Visibility Timeout and Long Polling
1. **Long Polling (`WaitTimeSeconds = 20`)**: Rather than returning immediately with empty responses (short polling), long polling keeps the HTTP connection open up to 20 seconds waiting for messages to arrive. This eliminates empty receives, reduces AWS API billing costs by up to 90%, and reduces message delivery latency.
2. **Visibility Timeout**: When a consumer worker receives a message, SQS makes it invisible to other consumer workers for the duration of the Visibility Timeout (e.g., 30s). If the worker crashes or fails to call `DeleteMessage` before the timeout expires, the message becomes visible again for another worker to process.
3. **Dead Letter Queue (DLQ)**: Configured via a Redrive Policy (`maxReceiveCount = 3 - 5`). If a poison message repeatedly causes consumers to crash, SQS automatically routes the message to a designated DLQ after $N$ failed receives, alerting on-call engineers while preventing queue head-of-line blocking.

---

## 5. Resilient Networking: VPC, ALB, and NLB

### Amazon VPC Multi-Tier Subnet Topology
A production VPC must span at least two (ideally three) Availability Zones configured with three distinct tiers of subnets:
1. **Public Subnets**: Contain internet-facing Application Load Balancers (ALB) and NAT Gateways. Direct route table entry pointing `0.0.0.0/0` to the Internet Gateway (`igw`).
2. **Private Application Subnets**: Contain ECS Fargate tasks, EKS worker pods, and backend Spring Boot microservices. Route table points `0.0.0.0/0` to the NAT Gateway located in the corresponding AZ (enabling secure outbound internet egress for third-party APIs without accepting inbound internet connections).
3. **Isolated Database Subnets**: Contain RDS PostgreSQL, Aurora clusters, and ElastiCache Redis nodes. No route to Internet Gateways or NAT Gateways. Traffic is strictly restricted to inbound connections from the Private Application Subnet security groups.

### VPC Endpoints (AWS PrivateLink)
Backend services inside private subnets frequently communicate with AWS services (S3, Secrets Manager, SQS, CloudWatch, KMS).
- Routing traffic across NAT Gateways incurs high hourly fees and data processing egress charges ($0.045/\text{GB}$).
- **Gateway Endpoints** (free of charge): Direct route table entries for Amazon S3 and Amazon DynamoDB traffic keeping packets entirely on the AWS private network backbone.
- **Interface Endpoints (PrivateLink)**: Provisions Elastic Network Interfaces (ENIs) with private IP addresses inside private subnets for services like Secrets Manager, SQS, KMS, and ECR. This guarantees zero public internet traversal and eliminates NAT Gateway bandwidth saturation.

### Application Load Balancer (ALB) vs Network Load Balancer (NLB)
- **Application Load Balancer (Layer 7)**: Operates at the HTTP/HTTPS/gRPC layer. Inspects HTTP headers, paths (`/api/orders`), and host headers for dynamic target group routing. Performs TLS termination, integrates natively with AWS WAF for DDoS/SQLi protection, and executes HTTP health checks (`/actuator/health/liveness`).
- **Network Load Balancer (Layer 4)**: Operates at the transport layer (TCP/UDP). Delivers ultra-low latency (sub-millisecond), handles tens of millions of requests per second, supports static Elastic IPs per AZ, and preserves client source IP addresses without HTTP header mutation.


## Internals

Deep dive into the operational mechanics, failure detection algorithms, token exchange protocols, and networking lifecycles underpinning AWS managed infrastructure.

---

### 1. Amazon RDS Multi-AZ Replication & Failover Mechanics

Understanding how Amazon RDS executes automated failovers prevents application connection storms and uncovers hidden client-side JVM DNS caching pitfalls.

```mermaid
sequenceDiagram
    autonumber
    participant App as Spring Boot App (JVM)
    participant DNS as Route 53 / Local DNS Cache
    participant Primary as Primary RDS Instance (AZ-a)
    participant Standby as Standby Replica (AZ-b)
    participant Monitor as RDS Host Health Monitor

    App->>DNS: Resolve db.orders.rds.amazonaws.com
    DNS-->>App: Returns IP-A (AZ-a)
    App->>Primary: Execute INSERT / UPDATE
    Primary->>Standby: Synchronous Block-Level Storage Replication
    Standby-->>Primary: Storage ACK
    Primary-->>App: Transaction Commit Complete

    Note over Primary: Hardware Fault / Hypervisor Kernel Panic
    Monitor->>Primary: Heartbeat probe fails (3 consecutive timeouts)
    Monitor->>Standby: Promote Standby to Primary (Read-Write)
    Monitor->>DNS: Update CNAME record to point to IP-B (AZ-b)
    
    Note over App: JDBC SocketTimeout / Connection Broken
    App->>DNS: Re-resolve db.orders.rds.amazonaws.com
    Note over App,DNS: If JVM networkaddress.cache.ttl = -1 (Infinite),<br/>JVM continues targeting dead IP-A!
    DNS-->>App: Returns IP-B (AZ-b)
    App->>Standby: Reconnects and resumes transactions
```

#### Physical Storage Replication vs Engine Streaming
In standard Amazon RDS Multi-AZ (non-Aurora):
1. Replication operates at the **physical storage volume block level** (synchronous block mirroring similar to DRBD), not PostgreSQL logical or streaming replication.
2. Every disk write issued by the database engine is committed only after the block is acknowledged by both the local primary EBS storage and the remote standby EBS storage across AZ network links.
3. Because replication is synchronous at the storage level, $RPO = 0$ (Zero data loss).
4. The standby database engine operates in recovery/standby mode and **cannot accept read queries** (unlike read replicas).

#### The Automated Failover Algorithm
Failover triggers automatically if the primary experiences:
- Loss of network connectivity to the Availability Zone.
- Compute hardware or hypervisor failure.
- Storage failure or EBS volume degradation.
- Planned maintenance (OS patching or database instance class resizing).

When failure is detected (typically within 15–30 seconds via internal health heartbeats):
1. The RDS control plane flips the canonical DNS CNAME record for the database endpoint from the primary's IP address to the standby's IP address.
2. The standby completes crash recovery and mounts its storage in read-write mode.
3. The entire failover process completes in $60-120\text{seconds}$.

#### The JVM DNS Caching Trap: `networkaddress.cache.ttl`
By default, the Java Virtual Machine historically cached successful DNS resolutions **forever** (`ttl = -1`) when a SecurityManager was present, or for an operating system default duration.
- During an RDS failover, Route 53 updates the CNAME in $< 5\text{seconds}$ with a 5-second TTL.
- If the Spring Boot JVM retains the old IP address in its internal `InetAddress` cache, connection pools (HikariCP) repeatedly attempt to connect to the dead host, causing indefinite application downtime even after RDS has successfully promoted the standby!
- **Senior Production Fix:** Set JVM network address cache TTL explicitly in application startup:
```java
java.security.Security.setProperty("networkaddress.cache.ttl", "5");
```

---

### 2. IAM Identity Federation & Token Exchange Protocols

Modern containerized applications running on ECS Fargate or EKS never manage static AWS access keys (`AKIA...`). They utilize dynamic STS token exchange.

#### Amazon ECS Task Role Credential Vending
How does a Java application in an ECS Fargate container obtain AWS credentials without any configuration files?

1. When an ECS task launches with a configured `taskRoleArn`, the ECS Agent configures a link-local network route to the AWS ECS Task Metadata Endpoint:
   ```bash
   http://169.254.170.2/v2/credentials/{credential-id}
   ```
2. The agent sets the environment variable `AWS_CONTAINER_CREDENTIALS_RELATIVE_URI` inside the container.
3. When the AWS SDK v2 `DefaultCredentialsProvider` initializes inside Spring Boot:
   - It checks environment variables (`AWS_ACCESS_KEY_ID`), system properties, and then inspects `AWS_CONTAINER_CREDENTIALS_RELATIVE_URI`.
   - The SDK issues an HTTP GET request to `http://169.254.170.2$AWS_CONTAINER_CREDENTIALS_RELATIVE_URI`.
   - The link-local metadata service calls AWS Security Token Service (`sts:AssumeRole`) on behalf of the task role and returns temporary credentials: `AccessKeyId`, `SecretAccessKey`, `Token` (session token), and `Expiration`.
4. The SDK caches these credentials in-memory and automatically initiates asynchronous background refresh before they expire (credentials typically have a 6-hour lifespan, refreshed when $< 15\text{minutes}$ remain).

#### Amazon EKS IAM Roles for Service Accounts (IRSA)
In EKS, pods authenticate via OpenID Connect (OIDC) identity federation:

```mermaid
sequenceDiagram
    autonumber
    participant Pod as EKS Pod (Spring Boot)
    participant K8s as Kubernetes API Server
    participant STS as AWS Security Token Service
    participant IAM as AWS IAM

    Note over Pod,K8s: Pod specifies ServiceAccount with eks.amazonaws.com/role-arn
    K8s->>Pod: Mounts signed OIDC projected service account token (JWT)<br/>Sets AWS_WEB_IDENTITY_TOKEN_FILE & AWS_ROLE_ARN
    Pod->>STS: AssumeRoleWithWebIdentity(RoleArn, TokenFile, RoleSessionName)
    STS->>IAM: Validates JWT against EKS OIDC Identity Provider public JWKS keys
    IAM-->>STS: JWT valid & audience matches sts.amazonaws.com
    STS-->>Pod: Returns temporary AWS credentials (AccessKey, SecretKey, SessionToken)
```

- EKS acts as an OpenID Connect (OIDC) identity provider.
- Kubernetes mounts a projected volume containing a cryptographically signed service account token (JWT) at `/var/run/secrets/eks.amazonaws.com/serviceaccount/token`.
- The AWS SDK reads the token and calls `sts:AssumeRoleWithWebIdentity`.
- AWS STS verifies the token against the cluster's OIDC discovery endpoint (`https://oidc.eks.<region>.amazonaws.com/id/...`), checks that the subject claim (`sub`) matches `system:serviceaccount:<namespace>:<serviceaccount-name>`, and issues temporary AWS credentials scoped strictly to that pod.

---

### 3. SQS Message Invisibility, Heartbeats, and Redrive

Amazon SQS is a distributed message queuing service that trades strict single-server FIFO constraints for massive horizontal scalability.

#### The Visibility Lifecycle
```mermaid
stateDiagram-v2
    [*] --> InQueue: Producer publishes message
    InQueue --> InFlight: Consumer issues ReceiveMessage
    state InFlight {
        [*] --> Processing: Worker begins processing
        Processing --> Extended: Worker sends ChangeMessageVisibility
        Extended --> Processing
    }
    InFlight --> Deleted: Worker calls DeleteMessage (Success)
    InFlight --> InQueue: Visibility Timeout expires (Crash or Timeout)
    InQueue --> DeadLetterQueue: ReceiveCount > maxReceiveCount
    Deleted --> [*]
    DeadLetterQueue --> [*]
```

1. **In-Flight State**: When a worker calls `ReceiveMessage`, SQS assigns the message an in-flight status and starts the **Visibility Timeout** clock (default: 30s). During this window, no other consumer polling the queue will receive this message.
2. **Heartbeat Extension (`ChangeMessageVisibility`)**:
   - If a batch processing task takes longer than the configured visibility timeout (e.g., generating an image or compiling a PDF taking 45 seconds when visibility timeout is 30 seconds), SQS will make the message visible to other workers *while the first worker is still processing*.
   - This results in **duplicate concurrent execution**.
   - **Senior Production Fix:** If processing duration is variable, the consumer must execute an asynchronous background heartbeat thread that periodically calls `ChangeMessageVisibility(receiptHandle, visibilityTimeout + 30)` until the task completes.
3. **Dead Letter Queue (DLQ) Redrive**:
   - Every time a message transitions from in-flight back to the queue because of a consumer crash or processing exception, SQS increments its internal `ApproximateReceiveCount` attribute.
   - When `ApproximateReceiveCount > maxReceiveCount`, SQS automatically diverts the poison message into the configured DLQ.

---

### 4. ALB Target Group Health Checks & Graceful Connection Draining

Deploying zero-downtime updates requires orchestrating the Application Load Balancer's target deregistration delay with Spring Boot's internal graceful shutdown.

```mermaid
sequenceDiagram
    autonumber
    participant Client as Web Client
    participant ALB as Application Load Balancer
    participant Target as Spring Boot Container (ECS/EKS)

    Note over Target: Orchestrator triggers deployment update
    ALB->>Target: Deregister target from Target Group
    Note over ALB: Target state: "draining" (Deregistration Delay: 30s)
    Note over ALB: ALB stops forwarding NEW incoming connections to Target
    Client->>Target: In-flight HTTP request continues processing
    Target-->>Client: 200 OK (Request finishes cleanly)
    
    Note over Target: Spring Boot server.shutdown=graceful activates<br/>Tomcat stops accepting new TCP connections
    Note over Target: Waiting for active worker threads to finish (timeout: 25s)
    Target->>Target: JVM terminates cleanly (Exit Code 0)
    Note over ALB: Deregistration delay reaches 30s -> Target removed
```

#### The Synchronization Invariant: `Deregistration Delay` vs `Shutdown Timeout`
When a container is targeted for termination during a rolling update:
1. The orchestrator calls `DeregisterTargets` on the ALB Target Group.
2. The ALB marks the container as `draining`. It **stops sending new incoming requests**, but keeps existing TCP connections open for the duration of the **Deregistration Delay** (default: 300s, production tuned: 20–30s).
3. Simultaneously, the orchestrator sends `SIGTERM` to the container.
4. If the container shuts down immediately (or has `server.shutdown=immediate`), it closes TCP sockets while the ALB still considers existing connections valid, triggering HTTP 502 Bad Gateway errors to clients.
5. **Senior Sizing Formula:**
   $$\text{ALB Deregistration Delay} \ge \text{Spring Graceful Shutdown Timeout} + \text{Max Request Processing Time}$$
   Example configuration:
   - ALB Target Group Deregistration Delay: `30 seconds`
   - Spring Boot `spring.lifecycle.timeout-per-shutdown-phase`: `25 seconds`
   - Orchestrator `stopTimeout` / `terminationGracePeriodSeconds`: `35 seconds`

## Related

- [AWS Data Engineering for DEA-C01](data-engineering.md)
- [AWS production scenarios](production.md)
- [AWS exercises](exercises.md)
