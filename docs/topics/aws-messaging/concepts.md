# AWS Messaging Concepts

Deep dive into Amazon Simple Queue Service (SQS), Amazon Simple Notification Service (SNS), and Amazon EventBridge.

---

## 1. Amazon Simple Queue Service (SQS)

Amazon SQS is a fully managed, serverless, distributed message queuing service that decouples application components.

### SQS Standard vs SQS FIFO

| Feature | SQS Standard | SQS FIFO (`.fifo`) |
|---|---|---|
| **Ordering** | Best-effort ordering; messages may arrive out of order | Strict FIFO (First-In, First-Out) ordering within each `MessageGroupId` |
| **Delivery Guarantee** | At-least-once (occasional duplicates) | Exactly-once processing (when deduplication ID is used) |
| **Throughput** | Nearly unlimited transactions per second | Standard: 300 msg/sec (3,000 with batching); High-throughput: up to 70,000 msg/sec |
| **Deduplication** | Application-managed | Automatic 5-minute sliding window via `MessageDeduplicationId` or SHA-256 body hash |
| **Cost** | \$0.40 per million requests | \$0.50 per million requests |
| **Primary Use Cases** | Asynchronous task processing, worker decoupling, batch jobs | Banking transactions, ledger operations, inventory allocation, ordered pipelines |

---

### Visibility Timeout Mechanics

In SQS, messages are **not** removed from the queue when polled by a consumer. Instead, SQS starts a temporary lease called the **Visibility Timeout**:

```mermaid
sequenceDiagram
    autonumber
    participant P as Producer
    participant Q as SQS Queue
    participant C1 as Consumer Worker 1
    participant C2 as Consumer Worker 2

    P->>Q: SendMessage(Order#101)
    Note over Q: Message stored redundantly in queue (State: Visible)

    C1->>Q: ReceiveMessage()
    Q-->>C1: Returns Order#101 + ReceiptHandle_A
    Note over Q: Visibility Timeout starts (e.g. 30s)<br/>(State: In-Flight / Invisible)

    rect rgb(240, 240, 240)
        Note over C1: Worker 1 processing Order#101...
        C2->>Q: ReceiveMessage()
        Q-->>C2: (Empty - Order#101 is invisible!)
    end

    alt Processing succeeds before VisibilityTimeout expires
        C1->>Q: DeleteMessage(ReceiptHandle_A)
        Note over Q: Message permanently deleted!
    else Worker crashes or processing exceeds VisibilityTimeout
        Note over Q: VisibilityTimeout (30s) expires!<br/>Message transitions back to Visible state
        C2->>Q: ReceiveMessage()
        Q-->>C2: Returns Order#101 + ReceiptHandle_B
        Note over C2: Worker 2 reprocesses Order#101!
    end
```

Key principles of Visibility Timeout:
- **Default**: 30 seconds (configurable up to 12 hours).
- **Lease Extension**: If processing takes longer than expected, consumers can issue `ChangeMessageVisibility(ReceiptHandle, VisibilityTimeoutSeconds)` to extend the lease and prevent duplicate delivery.
- **Rule of Thumb**: For AWS Lambda, set SQS `VisibilityTimeout >= 6 * Lambda Timeout`.

---

### Short Polling vs Long Polling

- **Short Polling (`WaitTimeSeconds = 0`)**: SQS samples a subset of distributed storage servers and returns immediately, even if no messages are found on those sampled servers. This leads to empty responses and high SQS API request costs.
- **Long Polling (`WaitTimeSeconds = 1 to 20`)**: SQS waits up to 20 seconds for messages to arrive on any server before returning an empty response.
  - Reduces empty `ReceiveMessage` responses by $>90\%$.
  - Slashes SQS API request costs.
  - Minimizes delivery latency for incoming messages.

---

### Dead Letter Queues (DLQ) and Redrive Policies

A Dead Letter Queue isolates "poison pill" messages that fail consumer processing repeatedly:

```json
{
  "deadLetterTargetArn": "arn:aws:sqs:us-east-1:123456789012:orders-dlq",
  "maxReceiveCount": 5
}
```

- **`maxReceiveCount`**: The number of times a message can be received by consumers (via `ApproximateReceiveCount`) before SQS automatically forwards it to the DLQ.
- **Redrive Allow Policy**: Placed on the DLQ to restrict which source queues are permitted to dead-letter messages to it.
- **DLQ Redrive**: AWS SQS supports managed DLQ redrive back to the source queue once bugs are fixed.

---

## 2. Amazon Simple Notification Service (SNS)

Amazon SNS is a fully managed publish/subscribe (pub/sub) service enabling one-to-many message fanout.

### SNS Fanout Architecture

Producers publish a single event to an SNS topic. SNS immediately pushes copies to multiple subscribers: SQS queues, AWS Lambda functions, HTTP/S webhooks, and mobile push notifications.

```mermaid
flowchart LR
    P["Payment Service"] -->|Publish PaymentCompleted| Topic["SNS Topic: order-events"]
    Topic -->|Fanout| Q1["SQS: Fraud Detection Queue"]
    Topic -->|Fanout| Q2["SQS: Shipping Queue"]
    Topic -->|Fanout| Q3["SQS: Analytics Queue"]
    Topic -->|Push| Webhook["Partner HTTP Webhook"]
```

### Subscription Filter Policies

By default, an SNS topic fans out every message to all subscribers. **Subscription Filter Policies** filter events at the SNS edge so subscribers only receive relevant messages:

```json
{
  "eventType": ["PaymentCompleted", "RefundIssued"],
  "amount": [{"numeric": [">=", 100]}],
  "region": ["us-east-1", "eu-west-1"]
}
```

- **`FilterPolicyScope`**: Evaluates filters against either `MessageAttributes` (default) or `MessageBody` (payload JSON).
- Offloads filtering compute and network egress from downstream worker fleets.

---

## 3. Amazon EventBridge

Amazon EventBridge is a serverless, schema-aware event bus designed for event-driven architectures, SaaS partner event ingestion, and scheduled cron jobs.

### Core Primitives

1. **Event Bus**: The ingestion endpoint. AWS provides a `default` bus (for AWS service events like S3, EC2), custom event buses (for application domain events), and partner event buses (e.g. Datadog, Stripe).
2. **Rules**: Evaluate incoming event JSON against pattern filters.
3. **Targets**: Over 30 AWS destinations (SQS, SNS, Step Functions, Lambda, Kinesis, ECS tasks, API Destinations for external HTTP APIs).
4. **Scheduler**: A separate capability for time-based triggers — one-time (`at(…)`), `rate()`, or `cron()` schedules delivering a payload to any AWS target. See [delayed and scheduled delivery](#4-delayed-and-scheduled-delivery).

### EventBridge Pattern Matching

EventBridge rules match event fields using declarative JSON patterns:

```json
{
  "source": ["ecommerce.orders"],
  "detail-type": ["OrderPlaced"],
  "detail": {
    "status": ["CONFIRMED"],
    "totalAmount": [{"numeric": [">", 250]}],
    "customer": {
      "tier": ["VIP", "PLATINUM"]
    }
  }
}
```

---

## 4. Delayed and Scheduled Delivery

"Trigger this event at a fixed later time" has three native mechanisms, chosen by the
length and shape of the delay.

### SQS `DelaySeconds` — delays up to 15 minutes

| Scope | Mechanism | Range | Caveat |
|---|---|---|---|
| Queue-wide | `DelaySeconds` queue attribute | 0–900 s | Every message stays hidden that long after `SendMessage` |
| Per-message | `DelaySeconds` on the `SendMessage` call | 0–900 s | Overrides the queue default — the "delay this one event" case |
| In-flight | `ChangeMessageVisibility` on a received message | 0–43,200 s (12 h) | Re-hides an in-flight message — backoff, not initial scheduling |

Semantics: a delayed message **is stored in the queue but invisible** — `ReceiveMessage`
does not return it until the delay elapses. It still counts against quotas, and in FIFO
a delayed message can block later messages in the same `MessageGroupId`.

!!! warning "FIFO limitation"
    SQS FIFO queues do **not** support per-message delay. `DelaySeconds` can only be set
    at the queue level and applies to every message. Per-event delays require a Standard
    queue or EventBridge Scheduler.

### EventBridge Scheduler — delays beyond 15 minutes or wall-clock times

`aws scheduler create-schedule` supports `at(2026-12-10T15:30:00)` one-time schedules,
`rate(5 minutes)`, and `cron()` expressions, delivering a payload to ~270 AWS targets
(Lambda, SQS, SNS, Step Functions, and others). This is the tool for:

- "Send this reminder in 3 days" or "run the billing job at 9am tomorrow"
- Delays longer than the 15-minute SQS ceiling
- Per-event schedules created dynamically — `CreateSchedule` when the event occurs,
  `DeleteSchedule` (or `ScheduleExpression` auto-deletion) after it fires

### SNS has no delay primitive

SNS publishes are immediate. Route the delay through a downstream service:
**SNS → SQS with `DelaySeconds` → consumer**, or **SNS → EventBridge Scheduler → target**.
The delay lives in the queue or the schedule, never in the topic.

### Chained delayed triggers — "run task B two hours after task A"

When the delayed action is *part of* a larger operation — not just a message delivered
late — Step Functions' `Wait` state is the intended primitive. The wait lives inside the
workflow execution, so A → wait → B is one traceable unit with retries, timeouts, and
`Catch` on both sides:

```json
{
  "RunTaskA": {
    "Type": "Task",
    "Resource": "arn:aws:states:::sqs:sendMessage",
    "Parameters": { "QueueUrl": "…", "MessageBody.$": "$" },
    "Next": "WaitTwoHours"
  },
  "WaitTwoHours": {
    "Type": "Wait",
    "Seconds": 7200,
    "Next": "RunTaskB"
  },
  "RunTaskB": {
    "Type": "Task",
    "Resource": "arn:aws:states:::sqs:sendMessage",
    "Parameters": { "QueueUrl": "…", "MessageBody.$": "$" },
    "End": true
  }
}
```

- `Seconds` / `SecondsPath` — fixed duration, or a duration read from the event input
  (`$.detail.delay`) when the wait varies per execution.
- `Timestamp` / `TimestampPath` — wait until a wall-clock time carried in the event.
- `.waitForTaskToken` on a `Task` — pauses until an external system calls
  `SendTaskSuccess`, covering human-approval or async-callback waits that no timer
  can express.

Two constraints: Standard workflows only (Express caps total execution at 5 minutes,
so it can never hold a 2-hour wait), and billing is per state transition — a `Wait`
itself is nearly free, but avoid it inside hot loops.

The lighter alternative is EventBridge Scheduler per event: the code that launches task A
calls `CreateSchedule(at(now + 2h))` targeting task B, with `ActionAfterCompletion: DELETE`.
That works when B is a genuinely separate event — but A and B share no execution, so
correlation is the application's job (propagate an ID through the payload). Choose Step
Functions when the chain *is* the business operation; choose Scheduler when only the
timing is shared.

### Choosing a delay mechanism

| Requirement | Mechanism |
|---|---|
| Delay one message ≤ 15 min (Standard queue) | Per-message `DelaySeconds` |
| Delay everything uniformly ≤ 15 min | Queue `DelaySeconds` |
| Delay > 15 min, or a specific wall-clock time | EventBridge Scheduler `at()` |
| Re-delay an in-flight message (backoff) | `ChangeMessageVisibility` |
| FIFO with per-event delay | Not supported — queue-level delay, or Scheduler → FIFO queue |
| Task A → wait N hours → task B, one traceable operation | Step Functions `Wait` (Standard) |
| Wait for external completion (approval, callback) | Step Functions `.waitForTaskToken` |
| Delay because the consumer is busy | Wrong tool — use visibility timeout + backoff, not scheduled redelivery |

```mermaid
flowchart TD
    E["Event occurs now,<br/>must trigger later"] --> D{How much later?}
    D -->|"≤ 15 min"| S{Standard or FIFO?}
    S -->|Standard| PM["SendMessage<br/>DelaySeconds=N<br/>(per-message)"]
    S -->|FIFO| QD["Queue DelaySeconds=N<br/>(applies to all messages)"]
    D -->|"> 15 min or a clock time"| EB["EventBridge Scheduler<br/>at(…)/cron() → target"]
    D -->|"next step in a workflow"| SF["Step Functions Wait<br/>Task A → Wait → Task B"]
    PM --> R["Consumer receives after delay"]
    QD --> R
    EB --> R
    SF --> R
```

---

## 5. Comprehensive Comparison Matrix

When should an architect select Kafka, RabbitMQ, SQS, SNS, or EventBridge?

| Dimension | Apache Kafka | RabbitMQ | Amazon SQS | Amazon SNS | Amazon EventBridge |
|---|---|---|---|---|---|
| **Paradigm** | Distributed Append-Only Commit Log | Smart Broker / Dumb Consumer Queue & Exchange | Distributed Pull-based Buffer Queue | Managed Push Pub/Sub Topic | Serverless Event Bus with Pattern Rules |
| **Consumption Model** | Pull (Consumer groups, offset cursor) | Push (AMQP Channel dispatch / `basicQos`) | Pull (`ReceiveMessage` polling) | Push (HTTP, SQS, Lambda) | Push to managed targets |
| **Ordering** | Strict order per partition | Strict FIFO per queue | Best-effort (Standard) / Strict FIFO per `MessageGroupId` | No ordering (Standard) / Strict FIFO (`.fifo` topic) | No ordering (Standard) / Strict FIFO (with SQS FIFO target) |
| **Message Replay** | Native (rewind consumer offset indefinitely) | No (messages deleted upon ACK) | No (messages deleted upon `DeleteMessage`) | No (fire-and-forget push) | Native Archive & Replay (time-window replay) |
| **Throughput** | Millions of msg/sec per cluster | 50,000–100,000 msg/sec per node | Unlimited (Standard) / 70k msg/sec (FIFO) | Millions of msg/sec | ~10,000–20,000 events/sec (soft quota, extendable) |
| **Retention** | Days to years (disk bound) | Transient (cleared upon ACK) | Up to 14 days | Transient (pushed immediately) | Up to 14 days (EventBridge Archive) |
| **Filtering Capabilities** | Client-side or Kafka Streams / ksqlDB | AMQP Exchanges (Direct, Topic wildcard, Headers) | None on queue (subscriber pulls all messages) | Subscription Filter Policies (Attributes / Body) | Advanced JSON content matching (prefixes, numeric ranges, existence) |
| **Operational Overhead** | High (ZooKeeper/KRaft, ISR, broker tuning) | Moderate (Erlang VM, clustering, Mnesia/Raft) | Zero (Fully managed serverless) | Zero (Fully managed serverless) | Zero (Fully managed serverless) |
| **Pricing Model** | Provisioned broker nodes / MSK instance hours | Provisioned compute nodes / EC2 | Pay per API request (\$0.40 / million) | Pay per publish / delivery (\$0.50 / million) | Pay per ingested event (\$1.00 / million) |
| **Best Fit** | Real-time stream processing, event sourcing, CDC, log pipelines | Complex routing, low latency microservice RPC, legacy enterprise AMQP | Asynchronous worker queues, batch pipelines, serverless throttling | Fast pub/sub fanout, mobile/email push, SQS broadcast | Cross-account event mesh, SaaS integrations, business workflow triggers |

---


## Internals

Internal mechanics, distributed state machines, replication topologies, and partition models powering Amazon SQS, SNS, and EventBridge.

---

### 1. Amazon SQS Distributed Queue Architecture

Amazon SQS is built as a massive, multi-tenant distributed system distributed across multiple Availability Zones (AZs) in an AWS Region.

#### Redundant Multi-AZ Storage

When a producer calls `SendMessage`:
1. SQS writes the message redundantly across a fleet of storage servers in different AZs.
2. Only after achieving quorum write confirmation across multiple servers does SQS return HTTP 200 with the `MessageId`.
3. Highly distributed, consensus-free storage enables virtually infinite horizontal scale for Standard queues, but introduces fundamental distributed systems trade-offs:
   - **Occasional Out-of-Order Delivery**: Different storage servers may receive or return messages in slightly varying order.
   - **At-Least-Once Delivery**: If a server hosting a copy of a message is temporarily slow to register a deletion, that copy might be returned on a subsequent receive call.

```mermaid
flowchart TD
    P["Producer Client"] -->|SendMessage| LB["SQS Frontend Load Balancer"]
    subgraph Region["AWS Region (Multi-AZ)"]
        subgraph AZ1["Availability Zone A"]
            S1["Storage Node A1"]
        end
        subgraph AZ2["Availability Zone B"]
            S2["Storage Node B1"]
        end
        subgraph AZ3["Availability Zone C"]
            S3["Storage Node C1"]
        end
    end
    LB -->|Quorum Replication| S1
    LB -->|Quorum Replication| S2
    LB -->|Quorum Replication| S3
```

---

### 2. The Visibility Timeout & Receipt Handle State Machine

In SQS, messages are never deleted on receipt. Instead, SQS uses an ephemeral lease mechanism governed by **Receipt Handles**.

#### State Machine Transitions

```mermaid
stateDiagram-v2
    [*] --> Visible: SendMessage()
    Visible --> InFlight: ReceiveMessage()
    note right of InFlight: Message invisible to others.<br/>SQS issues ReceiptHandle_1.<br/>VisibilityTimeout timer running.

    InFlight --> Deleted: DeleteMessage(ReceiptHandle_1)
    note right of Deleted: Processing completed.<br/>Message permanently purged.

    InFlight --> Visible: VisibilityTimeout Expires OR<br/>ChangeMessageVisibility(0)
    note left of Visible: Worker crashed or timed out.<br/>ApproximateReceiveCount incremented!

    InFlight --> InFlight: ChangeMessageVisibility(t > 0)
    note right of InFlight: Heartbeat extends lease!

    Visible --> DLQ: ApproximateReceiveCount >= maxReceiveCount
    note left of DLQ: Sidelined to Dead Letter Queue
```

#### Receipt Handle Lifecycle

- **Opaque Ephemeral Token**: When `ReceiveMessage` returns a message, SQS generates a unique `ReceiptHandle` tied to that specific delivery attempt.
- **Multiple Receives**: If a message becomes visible again and is received a second time, SQS issues a *new* `ReceiptHandle`. Calling `DeleteMessage` using an old expired receipt handle fails with `ReceiptHandleIsInvalid`.
- **ApproximateReceiveCount**: Every time a message moves from `Visible` to `InFlight`, SQS increments its `ApproximateReceiveCount`. When this value reaches `maxReceiveCount` in the `RedrivePolicy`, SQS moves the message to the DLQ on the next receive attempt.

---

### 3. SQS FIFO Internal Partitioning & Serialization

How does SQS FIFO guarantee strict ordering and exactly-once processing while scaling horizontally?

#### The MessageGroupId Partition Lane

In SQS FIFO, `MessageGroupId` is the partition key:

```mermaid
flowchart TD
    subgraph FIFO["SQS FIFO Queue"]
        subgraph G1["MessageGroupId: Account-101"]
            M1["Msg #1 (In-Flight with Worker A)"] --> M2["Msg #2 (BLOCKED)"] --> M3["Msg #3 (BLOCKED)"]
        end
        subgraph G2["MessageGroupId: Account-202"]
            M4["Msg #4 (In-Flight with Worker B)"] --> M5["Msg #5 (BLOCKED)"]
        end
        subgraph G3["MessageGroupId: Account-303"]
            M6["Msg #6 (Available for Worker C)"]
        end
    end
```

1. **Group Head Blocking**: When Worker A polls and receives `Msg #1` from `MessageGroupId: Account-101`, SQS locks the entire message group `Account-101`. **No consumer can receive `Msg #2` or `Msg #3` until `Msg #1` is deleted or its visibility timeout expires.**
2. **Inter-Group Parallelism**: Messages in `Account-202` and `Account-303` are completely independent and process in parallel on Worker B and Worker C.
3. **High-Throughput Mode**: By setting `DeduplicationScope: messageGroup` and `FifoThroughputLimit: perMessageGroupId`, throughput scales linearly with the number of unique message groups (up to 70,000 msg/sec).

#### 5-Minute Deduplication Sliding Window

- SQS maintains an in-memory deduplication cache of all message hashes (`MessageDeduplicationId` or SHA-256 body hash) for exactly **5 minutes (300 seconds)**.
- If a producer sends a message with an identical deduplication ID within 5 minutes, SQS acknowledges receipt successfully (`HTTP 200`) but **drops the duplicate without appending it to the queue**.
- If duplicate messages arrive after 5 minutes, SQS treats them as distinct messages.

---

### 4. Amazon SNS Push Pipeline & Retry Policies

Unlike SQS (which is pull-based), Amazon SNS is a **push delivery pipeline**:

1. **Delivery Attempts**: When a message is published to an SNS topic, the SNS delivery engine resolves all active subscriptions.
2. **Subscription Protocols**:
   - **SQS Endpoints**: SNS writes directly to the destination SQS queue using SQS `SendMessage`. If SQS is throttled or down, SNS retries automatically.
   - **HTTP/S Webhooks**: SNS executes HTTP POST requests with a 4-phase retry policy:
     - **Immediate Retries**: Instant retries without delay (e.g. 3 attempts).
     - **Linear Backoff**: Retries spaced evenly (e.g. every 10 seconds).
     - **Exponential Backoff**: Exponential delays with jitter.
     - **Fallback DLQ**: If all delivery attempts fail, SNS routes the notification to a configured SQS Dead Letter Queue attached to that subscription.

---

### 5. Amazon EventBridge Rule Evaluation Engine

EventBridge uses an asynchronous streaming rule evaluation engine:

1. **Event Ingestion**: Ingests JSON adhering to the OpenAPI 3.0 event envelope format (`id`, `version`, `account`, `time`, `region`, `source`, `detail-type`, `detail`).
2. **Deterministic Pattern Matching**: Evaluates event fields against registered JSON rules using a highly optimized trie-based prefix and predicate tree.
3. **Target Invocation**: Once matched, EventBridge asynchronously invokes targets. For AWS Lambda or Step Functions, EventBridge can batch events or execute single invocations with configurable retry policies and dead-letter queues.


## Related

- [Code Review](code-review.md)
- [Solutions](solutions.md)
- [Production](production.md)
- [Interview Questions](questions.md)
