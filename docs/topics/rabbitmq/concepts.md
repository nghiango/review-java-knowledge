# RabbitMQ Concepts & Architecture

RabbitMQ implements the AMQP 0-9-1 protocol, providing an intelligent message routing fabric that sits between producers and consumers.

---

## 1. The AMQP 0-9-1 Model

Unlike Kafka, where producers write directly to partitioned logs, AMQP decouples message publishing from message storage:

```mermaid
flowchart LR
    Producer["Producer Application"]
    subgraph AMQP["AMQP 0-9-1 Broker (Virtual Host)"]
        Ex["Exchange"]
        B1["Binding 1"]
        B2["Binding 2"]
        Q1[("Queue A")]
        Q2[("Queue B")]
    end
    ConsumerA["Consumer A"]
    ConsumerB["Consumer B"]

    Producer -->|Publish(Exchange, RoutingKey)| Ex
    Ex -->|Matches Key| B1 --> Q1
    Ex -->|Matches Pattern| B2 --> Q2
    Q1 -->|Deliver| ConsumerA
    Q2 -->|Deliver| ConsumerB
```

- **Virtual Host (`vhost`)**: A logical grouping of exchanges, queues, and user permissions within a RabbitMQ cluster. Provides multi-tenant isolation.
- **Connection**: A heavy, long-lived TCP socket connection between client and broker.
- **Channel**: A lightweight, multiplexed virtual connection within a single TCP connection. Applications create multiple channels to publish or consume concurrently without TCP connection overhead.

---

## 2. Exchange Types and Routing Semantics

An **Exchange** receives messages from producers and examines message properties (routing keys and headers) to route copies to zero or more bound queues:

| Exchange Type | Routing Logic | Use Case |
|---|---|---|
| **Direct** | Exact string match between message routing key and binding key | Point-to-point task routing (e.g. `orders.create`) |
| **Fanout** | Broadcasts blindly to all bound queues, completely ignoring the routing key | Pub/Sub notifications, audit fanout, cache invalidation broadcast |
| **Topic** | Pattern matching with wildcards: `*` matches exactly 1 word; `#` matches 0 or more words | Event hierarchies (e.g. `europe.orders.#`, `*.payment.*`) |
| **Headers** | Matches message header key-value pairs (`x-match: all` or `any`), ignoring routing key | Multi-attribute metadata routing |

### Topic Exchange Wildcards Example

```text
Binding Key: "audit.*.login"
Matches:     "audit.user.login", "audit.admin.login"
Fails:       "audit.security.admin.login" (has two words between audit and login)

Binding Key: "audit.#"
Matches:     "audit.user", "audit.security.admin.login", "audit"
```

---

## 3. Durability and Persistence

In RabbitMQ, true durability requires coordinating three distinct layers:

1. **Durable Exchange**: Declared with `durable = true`. Survives broker reboot.
2. **Durable Queue**: Declared with `durable = true`. Queue metadata survives broker reboot.
3. **Persistent Message**: Published with `delivery_mode = 2` (or `MessageProperties.PERSISTENT_TEXT_PLAIN`). Written to disk and committed via `fsync`.

> [!WARNING]
> Publishing a message with `delivery_mode = 1` (transient) to a `durable = true` queue means that if RabbitMQ restarts, the queue survives, but all transient messages inside it are permanently erased!

---

## 4. Message Acknowledgment and Delivery Modes

RabbitMQ tracks the state of every individual message in flight:

```mermaid
sequenceDiagram
    participant Broker as RabbitMQ Broker
    participant Consumer as Worker Application

    Broker->>Consumer: basic.deliver (DeliveryTag: 101, redelivered: false)
    Note over Consumer: Executes payment & database write
    alt Processing Succeeded
        Consumer->>Broker: basic.ack(101, multiple: false)
        Note over Broker: Message purged from queue
    alt Business / Validation Failure (Deterministic Poison Pill)
        Consumer->>Broker: basic.nack(101, multiple: false, requeue: false)
        Note over Broker: Routed to Dead Letter Exchange (DLX)
    alt Transient Network Timeout
        Consumer->>Broker: basic.nack(101, multiple: false, requeue: true)
        Note over Broker: Reinserted at head of queue
    end
```

- **`AcknowledgeMode.NONE` (Auto-Ack)**: The broker acknowledges the message as soon as it transmits the bytes onto the TCP socket. Extreme risk of message loss if the consumer crashes before processing completes.
- **`AcknowledgeMode.MANUAL`**: The application controls acknowledgment timing. `channel.basicAck()` must be called strictly after database and external side-effects complete.
- **Requeue Pitfall**: Rejecting deterministically invalid messages with `requeue = true` creates an immediate 100% CPU infinite redelivery loop.

---

## 5. Dead Letter Exchanges (DLX) and Time-To-Live (TTL)

A Dead Letter Exchange (DLX) is a standard AMQP exchange configured to receive messages that cannot be processed or have expired:

```mermaid
flowchart LR
    Queue["Main Queue<br/>x-dead-letter-exchange: dlx.orders<br/>x-dead-letter-routing-key: deadletter<br/>x-message-ttl: 60000"]
    DLX{"Dead Letter Exchange<br/>(dlx.orders)"}
    DLQ[("Dead Letter Queue<br/>(dlq.orders)")]

    Queue -->|1. TTL Expiration (60s)| DLX
    Queue -->|2. basic.nack(requeue=false)| DLX
    Queue -->|3. x-max-length overflow| DLX
    DLX -->|Routing Key: deadletter| DLQ
```

- **Dead-Letter Triggers**:
  1. `basic.reject` or `basic.nack` with `requeue = false`.
  2. Message expires due to per-queue or per-message TTL (`x-message-ttl`).
  3. Queue length limit exceeded (`x-max-length` or `x-max-length-bytes`).
- **Dead-Letter Headers**: RabbitMQ annotates dead-lettered messages with an `x-death` header array containing the original queue, reason, exchange, and timestamp.

---

## 6. Prefetch Count and Fair Dispatching (`basic.qos`)

RabbitMQ pushes messages to consumers over TCP. Without flow control, it flushes all available messages to whichever worker connected first:

```mermaid
flowchart TD
    subgraph Unbounded["Unbounded Prefetch (prefetch = 0 / default)"]
        direction TB
        Q1["Queue (1,000 heavy jobs)"] -->|Flushes all 1,000 jobs| W1["Worker 1 (Memory Spikes -> OOM)"]
        Q1 -.->|0 jobs assigned| W2["Worker 2 (Sits Idle)"]
    end
    subgraph Fair["Fair Dispatch (prefetch = 1)"]
        direction TB
        Q2["Queue (1,000 heavy jobs)"] -->|1 job| W3["Worker 1 (Processes Job 1)"]
        Q2 -->|1 job| W4["Worker 2 (Processes Job 2)"]
    end
```

- **`prefetchCount = 1`**: Guarantees fair dispatch across competing consumers on slow/heavy workloads. A worker only receives a new job after acknowledging the current one.
- **`prefetchCount = 20–100`**: Recommended for high-throughput lightweight tasks, filling the network pipeline without overwhelming consumer memory.

---

## 7. Publisher Confirms and Return Callbacks

In standard AMQP publishing, `basic.publish` is asynchronous. To verify broker persistence:

1. **Publisher Confirms (`confirm-type: correlated`)**: The broker issues a `basic.ack` back to the publisher once the message is written to disk or committed across a quorum. Spring AMQP wraps this in a `CorrelationData` future.
2. **Returns Callback (`mandatory = true`)**: If a message reaches an exchange, but no queues are bound with a matching routing key, setting `mandatory = true` forces the broker to return the message via `basic.return` rather than silently discarding it.

---

## 8. Quorum Queues vs Classic Mirrored Queues

| Feature | Classic Mirrored Queues (HA) | Quorum Queues (`x-queue-type: quorum`) |
|---|---|---|
| **Consensus Algorithm** | Ad-hoc primary-replica mirroring | **Raft Consensus** |
| **Status** | Deprecated in 3.8, removed in 4.0 | **Current Production Standard** |
| **Split-Brain Behavior** | Divergent message logs during network partitions | Safe: requires majority quorum ($N/2 + 1$) |
| **Cluster Rolling Upgrades** | Fragile synchronization pauses | Seamless rolling upgrades |
| **Poison Pill Detection** | Requires external headers | Native `x-delivery-count` header tracking |


## Internals

RabbitMQ is built on the **Erlang Open Telecom Platform (OTP)** and the **BEAM virtual machine**, giving it unique concurrency, fault-isolation, and clustering characteristics.

---

### 1. Erlang Process Model and Queue Concurrency

In RabbitMQ, every entity (connection, channel, queue) is an isolated, lightweight **Erlang actor process**:

```mermaid
flowchart TD
    subgraph BEAM["Erlang BEAM Virtual Machine (Single Node)"]
        ConnProcess["Connection Process<br/>(Supervises TCP socket)"]
        Chan1["Channel Process 1<br/>(State machine)"]
        Chan2["Channel Process 2<br/>(State machine)"]
        QProcess["Queue Process<br/>(Sequential Message Mailbox)"]
    end

    ConnProcess --> Chan1
    ConnProcess --> Chan2
    Chan1 -->|Publish message| QProcess
    Chan2 -->|Consume message| QProcess
```

#### The Single-Queue Concurrency Limit

- Each queue is managed by **exactly one** Erlang actor process.
- Erlang processes have no shared memory; communication occurs exclusively via message passing into the process's mailbox.
- Because an individual Erlang process runs on a single CPU core at any instant, a single classic queue has a hard throughput ceiling (typically 30,000 to 50,000 messages per second).
- To scale beyond a single CPU core, systems shard messages across multiple queues using the **Consistent Hash Exchange** plugin (`x-consistent-hash`).

---

### 2. AMQP Protocol Framing Mechanics

The AMQP 0-9-1 wire protocol transfers messages as structured binary frames over TCP:

```mermaid
sequenceDiagram
    participant Client as Client Application
    participant Broker as RabbitMQ Broker

    Note over Client,Broker: Publishing a single message requires 3 frames
    Client->>Broker: 1. Method Frame (basic.publish: exchange, routing_key, mandatory)
    Client->>Broker: 2. Header Frame (basic.properties: delivery_mode=2, headers, contentType)
    Client->>Broker: 3. Body Frame (Binary payload bytes, chunked if > max_frame_size)
```

- **Frame Anatomy**: Every frame begins with a 1-byte type (Method, Header, Body, Heartbeat), a 2-byte channel number, a 4-byte payload size, the payload bytes, and a 1-byte end-of-frame delimiter (`0xCE`).
- **Heartbeat Frames**: Sent bidirectionally at `heartbeat` intervals (default 60s) on channel 0. If two consecutive heartbeats are missed, the TCP socket is closed immediately.

---

### 3. Raft Consensus in Quorum Queues

Quorum queues use a dedicated implementation of the **Raft consensus algorithm** written in Erlang (`ra` library):

```mermaid
flowchart TD
    subgraph Cluster["3-Node RabbitMQ Cluster"]
        Leader["Node 1 (Raft Leader)<br/>Appends write to WAL"]
        Follower1["Node 2 (Raft Follower)<br/>Replicates WAL"]
        Follower2["Node 3 (Raft Follower)<br/>Replicates WAL"]
    end

    Publisher["Publisher (Confirms enabled)"] -->|Publish| Leader
    Leader -.->|Raft AppendEntries RPC| Follower1
    Leader -.->|Raft AppendEntries RPC| Follower2
    Follower1 -- Ack --> Leader
    Note over Leader: Quorum reached (2/3 replicas committed)
    Leader -- basic.ack (Publisher Confirm) --> Publisher
```

- **Write-Ahead Log (WAL)**: All incoming messages and state transitions are appended to an on-disk Raft segment log before acknowledging.
- **Majority Quorum ($Q = \lfloor N/2 \rfloor + 1$)**: For a 3-node quorum queue, 2 nodes must commit the write. For a 5-node queue, 3 nodes must commit.
- **No Split-Brain**: Unlike legacy classic mirrored queues that allowed inconsistent split-brain states during network partitions, Raft mathematically prevents multiple active leaders.

---

### 4. RabbitMQ Flow Control and Backpressure

RabbitMQ implements a multi-tiered flow control system to prevent fast producers from overwhelming slow consumers and exhausting broker memory:

```mermaid
flowchart TD
    subgraph FlowControl["Credit-Based Flow Control Chain"]
        SocketReader["Socket Reader Process"]
        ChannelProcess["Channel Process"]
        QueueProcess["Queue Process"]

        SocketReader -->|Grants credit tokens| ChannelProcess
        ChannelProcess -->|Grants credit tokens| QueueProcess
    end
    subgraph Alarms["Cluster-Wide Resource Alarms"]
        MemCheck{"RAM > vm_memory_high_watermark (40%)?"}
        DiskCheck{"Free Disk < disk_free_limit (50MB)?"}
    end

    Alarms -->|Alarm Tripped| SocketReader
    Note over SocketReader: Stops reading TCP socket (TCP zero-window)<br/>Publishers freeze on socket write
```

1. **Internal Credit-Based Flow Control**: Each Erlang process in the message chain grants credit tokens to upstream processes. When a queue process becomes congested, it stops granting credit to the channel process, which stops granting credit to the socket reader.
2. **TCP Zero-Window Backpressure**: When the socket reader runs out of credit, it pauses calling `recv()` on the underlying Linux TCP socket. The OS TCP receive window shrinks to zero, causing the publishing client's OS socket buffer to fill and blocking the application's `RabbitTemplate.convertAndSend()` thread without dropping messages.
3. **Memory and Disk Alarms**: If cluster memory hits the high watermark (default 40% of host RAM) or disk space drops below the threshold, RabbitMQ immediately blocks all publisher socket readers cluster-wide while leaving consumers running to drain backlogged queues.
