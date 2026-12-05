# SAA-C03 Domain 2 — Resilience

This domain represents **26%** of scored content. Design for the stated failure and
traffic patterns, then specify how you would prove the workload recovers. [Official domain 2 objectives](https://docs.aws.amazon.com/aws-certification/latest/solutions-architect-associate-03/solutions-architect-associate-03-domain2.html)

## 2.1 Scale independently and contain failures

| Pattern | Use it when | Failure to design for |
|---|---|---|
| Stateless API behind ALB | HTTP routing and independent scaling across AZs | Local session state and cold starts can shift or fail requests during replacement. Externalize session state where appropriate. |
| API Gateway with Lambda or another integration | Managed API front door, authentication integrations, throttling, and usage controls fit the requirements | Downstream quotas, timeouts, and burst concurrency can still overload a dependency. |
| SQS work queue | A consumer needs bounded consumption, buffering, and retries | Visibility timeout, duplicate delivery, poison messages, and backlog age. Use idempotent writes and a DLQ redrive policy. |
| SNS fan-out | Multiple consumers need a copy of an event | Subscribe a queue per independently paced durable consumer. Handle each subscription's retries and dead letters. |
| EventBridge routing | Events need rule-based routing across applications or supported AWS sources | Plan target retries and dead letters, and use archive/replay only where configured and appropriate. |
| Step Functions | Multi-step workflows need explicit state, branching, retries, or compensation | Choose the workflow type for duration, throughput, execution semantics, and audit needs. Ensure side effects are safe to retry. |
| Kinesis Data Streams or MSK | Multiple consumers need a retained stream and replay | Ordering applies within a partition boundary. Hot keys and slow consumers can dominate lag. |

**Backpressure example.** The order API must stay responsive during a fulfillment outage.
Commit the order and an outbox event in the same transaction. A publisher sends the event
to a queue. Consumers process it at a safe concurrency and use the event ID to prevent
duplicate effects. Alarm on oldest message age and dead-letter volume, and test repair and
redrive. Sending to a queue after the database commit without a reliable handoff leaves a
gap where an acknowledged order can lose its event.

Select scaling signals that reflect demand. Request count per target can suit an HTTP tier.
For queue workers, backlog per worker or message age can be more useful than CPU alone.
Constrain worker concurrency to the database or external API capacity. For an older
application with limited change options, consider a load balancer, managed database
proxy, or replicated deployment only after checking session and write assumptions.

## 2.2 Design across failure domains

| Requirement | Design direction | Verify under failure |
|---|---|---|
| Continue after a task or instance failure | Health-based replacement and additional healthy targets | Health check accuracy, replacement time, and capacity under load. |
| Survive a single AZ failure | Distribute app replicas and dependencies across AZs. Choose a database and network design that tolerates that failure. | Spare capacity, database reconnect behavior, and whether surviving app subnets retain usable egress. |
| Recover from a broken database write or deletion | Versioning, point-in-time recovery, or isolated backups where supported | Which writes can be recovered, how to reconcile newer writes, and what recovery needs access to. |
| Survive a Region failure | Cross-Region recovery pattern with replicated dependencies and traffic failover | RTO and RPO, failback, data consistency, quotas, certificates, credentials, and operational access. |

### Compare disaster recovery strategies

| Strategy | What is ready in the second Region | When it fits |
|---|---|---|
| Backup and restore | Backups and reproducible infrastructure | A longer recovery window permits restoring data and deploying the stack. |
| Pilot light | Essential data and core services are ready, with app capacity deployed or activated during recovery | Recovery can accommodate app startup and scaling time. |
| Warm standby | A working, smaller stack serves or can immediately accept some traffic | Recovery requires a live destination that scales during failover. |
| Multi-site active-active | More than one Region already serves production requests | Near-continuous availability is worth the cost and complexity of multi-Region writes or routing. |

**Worked recovery test.** The business requires RTO ≤ 15 minutes and RPO ≤ 5 minutes.
In drills, backup and restore takes 55 minutes and restores data 60 minutes old.
Pilot light takes 23 minutes with two minutes of lost writes. Warm standby takes nine
minutes with two minutes of lost writes. Warm standby is the lowest tested option that
meets both targets. Include dependency recovery and validation in the timer. DNS health-based
routing helps cut over traffic, but client caching and existing connections can delay convergence.
[AWS disaster recovery strategies](https://docs.aws.amazon.com/wellarchitected/latest/framework/rel13-bp02.html)

### Know what a healthy failover looks like

- **Database:** distinguish an RDS Multi-AZ DB instance's standby, a Multi-AZ DB cluster,
  Aurora failover topology, and asynchronous read replicas. Test client reconnection and
  stale-read behavior in the actual topology. RDS Proxy can help with connection handling
  for supported workloads, while connection pinning and downstream limits still matter.
- **Traffic:** use health checks that reflect whether a target can serve traffic. Avoid
  creating a shared-dependency failure that withdraws every otherwise healthy target
  unless that is the intended response.
- **Operations:** use reproducible infrastructure, controlled configuration and immutable
  releases where practical. Use metrics, logs, and traces to see whether user-facing
  success rates and data integrity meet the recovery objective. Monitor service quotas
  in standby environments before failover.

??? question "Practice — Queue or stream?"
    Each submitted image must be processed by one available worker, and a late worker only
    needs work still pending. Another pipeline must let three consumer groups replay recent
    events independently. Which services fit?

    Use a queue such as SQS for the competing-worker workload. Use a retained stream such as
    Kinesis Data Streams or MSK for independent replay. Specify the retention window and
    partition strategy for the stream.

??? question "Practice — What is the missing AZ dependency?"
    App tasks run in two AZs, and the database supports failover. Both task subnets route
    external payments through an egress device in one AZ. What should a drill test?

    Remove that AZ and trace whether the surviving tasks can still reach the payment
    endpoint. Provide an egress design compatible with the required failure tolerance.
    Multi-AZ compute alone leaves the egress dependency unresolved.

## Related

- [SAA-C03 study plan](../solutions-architect-associate.md)
- [Performance choices](performance.md)
- [Messaging and delivery guarantees](../../aws-messaging/concepts.md)
