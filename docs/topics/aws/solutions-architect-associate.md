# AWS Solutions Architect – Associate (SAA-C03)

Practice choosing an architecture from constraints on security, failure recovery, performance, and cost. Begin with the workload's access patterns, steady and peak demand, and acceptable downtime and data loss. Use the official exam guide for the current scope and service list. [AWS exam guide](https://docs.aws.amazon.com/aws-certification/latest/solutions-architect-associate-03/solutions-architect-associate-03.html)

| Scored domain | Weight | Design decision to practice |
|---|---:|---|
| [Secure architectures](saa/security.md) | 30% | Design identity, network boundaries, workload security, and data protection. |
| [Resilient architectures](saa/resilience.md) | 26% | Choose failure domains, decoupling, and recovery methods. |
| [High-performing architectures](saa/performance.md) | 24% | Match storage, compute, databases, networks, and ingestion to access patterns. |
| [Cost-optimized architectures](saa/cost.md) | 20% | Compare total costs for compute, storage, databases, and networking. |

## Secure access and data

- **Identity.** Use short-lived workforce access via IAM Identity Center and workload roles for compute. For cross-account role access, reason about the role's trust policy and the caller's permission to assume it. Organizational SCPs set permission ceilings. Identity and resource policies still determine grants.
- **Network.** Place internet-facing load balancers at the entry boundary and keep application and database workloads private. Security groups are stateful, while network ACLs are stateless subnet rules. Choose gateway or interface endpoints as supported. Compare private service access using PrivateLink with network routing using peering or Transit Gateway.
- **Data.** Use TLS and appropriate at-rest encryption. Evaluate bucket and key policies separately for SSE-KMS. Use Secrets Manager for credentials that need managed rotation. Distinguish WAF request rules from Shield's DDoS protection and CloudTrail's API audit records.

## Resilience and recovery

**RTO** measures acceptable recovery time. **RPO** measures acceptable data loss expressed as time. Multi-AZ deployment addresses an AZ failure. Cross-Region recovery needs its own data replication, traffic failover, dependency, and failback plan. Backups address recovery cases such as corruption or deletion. Practice comparing backup and restore, pilot light, warm standby, and active-active against explicit RTO and RPO.

Buffer bursts with SQS, fan out notifications with SNS, and route events using EventBridge when consumers need rule-based selection. Use a stable deduplication key and bounded retries. Monitor message age and maintain a dead-letter recovery path. For relational databases, distinguish a Multi-AZ standby in a DB instance deployment from read replicas used to scale reads. Aurora and RDS Multi-AZ DB clusters have different reader and failover topologies.

## Performance and cost choices

| Requirement | Compare | Cost or performance trap |
|---|---|---|
| Serve static assets globally | S3 and CloudFront versus serving files from application tasks | Uncached origins and cross-Region traffic can raise cost and latency. |
| Scale an API | Lambda for compatible event or request workloads, ECS/Fargate for containers, EC2 when you need host control | Model peak concurrency and downstream capacity. More tasks also open more database connections. |
| Select storage | S3 for objects, EBS for block devices, EFS for shared files | Compare IOPS, throughput, retrieval costs, lifecycle transitions, and access pattern. |
| Select a database | RDS/Aurora for relational transactions, DynamoDB for designed key access, ElastiCache for hot reads | A cache needs invalidation and failure handling. DynamoDB needs a key design that distributes load. |
| Move and process data | DataSync for supported file transfers, DMS for database migration/CDC, Kinesis or MSK for live streams, Glue for ETL | Measure lag and throughput separately. Replay, transfer, and transformation can each dominate. |
| Ingest and route traffic | CloudFront for HTTP delivery and caching, Global Accelerator for supported global network entry points, Direct Connect or VPN for hybrid links | Choose based on routing, latency, redundancy, and data-transfer requirements. |
| Buy predictable capacity | On-Demand for flexibility, eligible commitments for steady usage, Spot for interruption-tolerant work | Right-size first and compare actual utilization, idle time, and deployment constraints. |

## Worked design — Retail orders

A retailer needs a public API, private customer data, recovery from one AZ failure, and burst handling during sales. Use an ALB across AZs, ECS tasks in private subnets, and a suitable Multi-AZ relational database for order writes. Store documents in a private S3 bucket. Push email and fulfillment work to a durable queue so spikes can drain at the downstream service's capacity. Use task roles scoped to the queue and required bucket objects, and monitor API latency, database connections, and queue age.

Test the design by drawing inbound requests, outbound dependencies, and the write and recovery paths. Then remove one AZ from the diagram. Check which capacity remains, whether clients reconnect, and whether downstream workers can drain the backlog. If the business adds a Region-loss requirement, write down a separate recovery plan and test it.

??? question "Read traffic doubles, but the primary database still has ample write capacity. What would you change?"
    Find which queries are expensive and whether they require fresh data. Cache suitable reads or route lag-tolerant queries to an appropriate replica. Keep correctness-sensitive reads on the write path when needed. Multi-AZ availability alone does not establish a read-scaling strategy.

??? question "How would you lower cost when a batch worker is idle most of the day?"
    Compare event-driven or scheduled capacity with always-on instances. Measure startup time and downstream throughput. Consider Spot only when work can tolerate interruption and resume without duplicating effects.

## Work through architecture constraints

### Availability, failover, and recovery are separate decisions

| Failure to design for | What to compare | Evidence to collect |
|---|---|---|
| One instance or task fails | Load balancer health checks and replacement through Auto Scaling or a container scheduler | Remaining capacity, health detection time, and retry behavior. |
| An AZ becomes unavailable | Placement across AZs, database failover topology, and independent network paths | Whether spare capacity absorbs traffic and how clients reconnect. |
| Region unavailable | Cross-Region backup and restore, pilot light, warm standby, or active-active | Measured replication lag, DNS or routing convergence, cutover time, and failback. |
| A bad migration deletes records | Point-in-time recovery or immutable backups with a rehearsed restore | Restore to an isolated target and reconcile writes made after the restore point. |

**Worked trade-off.** Orders require a Regional recovery target of 15 minutes and at most
five minutes of data loss. A restore drill takes 55 minutes and the backup is an hour old.
That design misses both targets. Test a warm standby with cross-Region data replication
and a scaled-down app stack. During the drill, measure the age of the last recoverable write,
time to promote the data store, time to cut traffic, and time to reach required capacity.
Replication can also copy bad writes, so keep a separate corruption recovery plan.
[AWS recovery strategies](https://docs.aws.amazon.com/wellarchitected/latest/framework/rel13-bp02.html)

### Trace the network and storage bills

Draw each hop before choosing an optimization. A private workload reading S3 through a NAT
gateway can use an S3 gateway endpoint if its routes, Region, and bucket policy permit it.
Traffic to external services still needs an appropriate egress path. Compare the fixed
and usage-based costs of interface endpoints, NAT, and transit attachments at projected
volumes. Also account for cross-AZ and cross-Region traffic. For storage, distinguish
capacity charges from request, retrieval, IOPS, throughput, and early deletion costs.

For capacity, compare your baseline and peaks separately. A predictable application baseline
may support a commitment after right-sizing. An interruptible queue-based batch worker can
use Spot with checkpointing. An interactive write API typically needs capacity that can
remain available through interruption. Evaluate total cost against the service objective.

## Exam-style cases

Pick an answer before opening each explanation. Then name the constraint that would make
one of the other choices appropriate.

??? question "1. Secure access — which two changes are required?"
    An EC2 application in account A reads objects encrypted with a customer-managed KMS key
    in account B. It uses an execution role in A directly. The existing permissions scope
    needs to be updated. Choose two.

    A. Allow the role to read the required objects through the identity and bucket policies.
    B. Authorize decryption for the role through the applicable IAM and KMS key policies.
    C. Add an inbound HTTPS rule to the application's security group.
    D. Authorize only the bucket listing action.

    **A and B.** S3 object reads and KMS decryption are separate authorizations across the
    account boundary. Inbound traffic does not grant either. Listing is distinct from
    reading object contents.

??? question "2. Resilience — choose a design for stalled fulfillment"
    Order writes must stay responsive during a 20-minute fulfillment outage. Fulfillment
    must catch up when it returns. Choose one.

    A. Increase the synchronous HTTP timeout to 25 minutes.
    B. Persist orders, reliably publish fulfillment work to SQS, and recover with idempotent consumers.
    C. Add a read replica and keep the same synchronous flow.
    D. Cache successful responses from the fulfillment server.

    **B.** A durable queue decouples the dependency. Use a reliable handoff such as an outbox
    so a successful order write does not lose its event. A timeout, replica, or cache does
    not preserve unfinished work.

??? question "3. Performance — choose a database access pattern"
    A known query must fetch one customer's most recent orders by time at high request rates.
    A DynamoDB table already has evenly distributed customers. Choose one.

    A. Scan and filter by customer.
    B. Query a key design with customer as partition key and time plus a tie-breaker as sort key.
    C. Put every order under a partition key named orders.
    D. Query the latest orders by sorting the whole table client-side.

    **B.** Query targets a known partition and can traverse sort keys in reverse order.
    Scanning reads across the table, and a shared partition key can concentrate demand.
    Check whether exceptionally busy customers need a different design.

??? question "4. Cost — choose the lowest-change network optimization"
    Private EC2 workers in one Region read large amounts from same-Region S3 through a NAT
    gateway. The application can keep its current S3 client. Choose one.

    A. Add an S3 gateway endpoint and use it in the applicable route tables.
    B. Increase instance size.
    C. Expose the instances on public IP addresses.
    D. Copy the data to another Region.

    **A.** The endpoint can route supported S3 traffic privately without that NAT path.
    Verify access policies and keep any egress needed for other services. The other
    choices do not directly remove this cost driver.


??? question "5. Recovery — choose the least costly design that passed the drill"
    An orders system needs a second Region, 15-minute RTO, and five-minute RPO. Tests measured
    backup/restore at 55/60 minutes, pilot light at 22/2, and warm standby at 9/2. Active-active
    measured 2/1 and costs twice the warm standby design. Which should the team choose?

    **Warm standby.** Pilot light meets the RPO but misses the RTO. Active-active exceeds
    both requirements at greater cost. Use measured recovery results and load-test the
    surviving stack, then repeat the drill after material changes.

### Design drill

For a new workload, write one page with access boundaries, expected load, RTO/RPO, and a cost
breakdown. Draw the normal path and then remove an AZ or Region. For each requirement, record
the service you chose, an alternative you rejected, and a measured acceptance criterion.

## Study and verify in order

1. Read each of the four chapters and use the exam guide's task list to identify unfamiliar services. For each design, write the two closest alternatives and the requirement that rules each out.
2. **Security drill.** In a sandbox, design a workload role that reads one synthetic S3 prefix. Test an allowed object read and a denied read outside the prefix. Trace network reachability and permissions separately. If you add SSE-KMS, verify an expected denial before granting decryption.
3. **Resilience drill.** Draw an API and an asynchronous worker across failure domains. Simulate a paused consumer in a sandbox, observe age and backlog, restore it, and check whether retries duplicate a write. If you build a recovery environment, measure time to recover and the newest recovered write.
4. **Performance drill.** Run a bounded test against synthetic data. Compare read latency and consistency under one change, such as a cache or a better database key. Record tail latency, errors, and any stale reads. Remove test resources afterward.
5. **Cost drill.** Build a cost model using measured usage and explicit pricing inputs. Compare at least two designs with the same service objectives. Include idle capacity, request volume, storage lifecycle, and transfer paths.
6. Complete official exam-style practice without notes. Use missed questions to revisit the exact task, and explain why each alternative is weaker under the stated constraints.

Use a sandbox and cost controls for any lab that creates AWS resources. The design exercises
also work on paper before you deploy. [Official AWS exam preparation](https://aws.amazon.com/certification/certification-prep/)

## Related

- [AWS backend architecture concepts](concepts.md)
- [AWS data engineering](data-engineering.md)
- [AWS Well-Architected Framework](https://docs.aws.amazon.com/wellarchitected/latest/framework/welcome.html)
