# SAA-C03 Domain 3 — Performance

This domain represents **24%** of scored content. Ask what limits throughput, latency,
scale, or freshness, and how you will measure the change. [Official domain 3 objectives](https://docs.aws.amazon.com/aws-certification/latest/solutions-architect-associate-03/solutions-architect-associate-03-domain3.html)

## 3.1 Storage — choose the access semantics first

| Need | Starting choice | Tune or verify |
|---|---|---|
| Object API, large files, static assets, backups, or a data lake | S3 | Parallel transfers, multipart upload, client reuse, cache policy, object layout, and operation rates. |
| Block device for a VM or database | EBS | Volume and instance throughput limits, IOPS, latency, queue depth, and AZ placement. Use SSD for typical random I/O requirements and compare HDD for supported throughput-heavy sequential access. |
| Multi-client Linux/POSIX file access | EFS where the NFS access model fits | Throughput mode, AZ placement, and metadata-heavy workloads. |
| Specific file system protocol or workload | FSx family, such as Windows File Server for SMB or Lustre for suitable parallel processing | Protocol support, throughput, deployment topology, and integration with the application's data. |
| Existing files need migration or local access backed by AWS | DataSync for transfers, Storage Gateway for supported hybrid access patterns | Network capacity, cutover, incremental synchronization, and local latency. |

Separate **IOPS** from **throughput**. At 3,000 operations/s with 16 KiB per operation the
payload rate is about 47 MiB/s. A larger request size can hit a throughput limit at the
same IOPS. Check both EBS and EC2 limits before provisioning a faster volume.

## 3.2 Compute — size and scale from the bottleneck

| Workload | Compare | Evidence |
|---|---|---|
| Short event-triggered work | Lambda and a compatible event source | Duration, concurrency, startup latency, event backlog, and downstream throttling. |
| Container workload | ECS or EKS on Fargate or EC2 where supported | Per-task resources, host or runtime needs, deployment overhead, and scaling signal. EKS fits teams that need the Kubernetes API and ecosystem. |
| Sustained CPU, memory, or specialized hardware need | EC2 families, AWS Batch for queued jobs, EMR for supported distributed data frameworks | CPU and memory utilization, accelerators, I/O, queue time, and cost per completed job. |
| Request burst | ALB and target tracking, serverless scaling, or a buffer | Ramp-up time, downstream capacity, quotas, and retry behavior. |

**Capacity example.** A Lambda API receives 500 requests/s, each running for 0.2 seconds.
Steady-state average concurrency is about **100**, before bursts, retries, or longer
tail latency. If the database can handle only 60 concurrent expensive operations,
raising Lambda concurrency can worsen the incident. Bound downstream concurrency,
optimize the operation, cache safe reads, or queue work that can finish asynchronously.
Distinguish reserved concurrency, which can cap the function, from provisioned concurrency,
which keeps configured execution environments initialized.

## 3.3 Databases — start with reads, writes, and consistency

| Requirement | Compare | Pitfall |
|---|---|---|
| Transactions with relational constraints | RDS or Aurora with a suitable engine | Tune queries and indexes first. Scale reads with appropriate replicas and account for lag. |
| Predictable key-based lookups at scale | DynamoDB with partition/sort keys and indexes designed for the query | Scan-heavy access and hot keys can limit performance. Choose consistency deliberately, including index read limitations. |
| Repeated hot lookups | ElastiCache with cache-aside or another appropriate strategy | Cache stampedes, eviction, stale values, and invalidation. |
| Repeated analytical joins and reports | Redshift, or Athena for querying files in place as appropriate | Warehouse workload contention, data layout, distribution, and scan volume. |
| Many short concurrent connections | RDS Proxy where supported, or carefully sized client pools | Proxying can reduce connection churn. It cannot make slow queries or overloaded writes fast. |

**Consistency example.** A customer reads an order immediately after checkout. If a read
replica is asynchronous, it may not return the just-written data. Keep this flow on an
appropriate consistent read path and send lag-tolerant reporting elsewhere. When migrating
a database, confirm engine compatibility, schema conversion, workload benchmarking and
cutover behavior. Use AWS DMS for supported full loads/CDC and evaluate schema conversion separately.

## 3.4 Networking — follow the request from client to target

| Requirement | Select | Verify |
|---|---|---|
| HTTP host and path routing | ALB | Target health, TLS, routing rules, and application timeouts. |
| TCP or UDP forwarding, or supported static addresses at the load balancer | NLB | Protocol, health settings, network behavior, and target capacity. |
| Insert a fleet of supported virtual network appliances | Gateway Load Balancer | Route symmetry and appliance scaling. |
| Cache web content near viewers | CloudFront | Cache key, TTL, private origin access, and origin load. |
| Accelerate eligible TCP/UDP traffic globally with static entry IPs | Global Accelerator | Endpoint health, traffic routing, and failover. |
| Connect two VPCs directly, many networks through a hub, or expose one private service | VPC peering, Transit Gateway, or PrivateLink respectively | Non-overlapping address space as required, routes, DNS, and whether the design needs transitive routing or only service access. |
| Connect an on-premises network | Site-to-Site VPN or Direct Connect | Redundancy, bandwidth, latency, failover, and encryption. |

Route 53 shapes DNS responses using policies such as weighted, latency, and failover routing.
A policy chooses which address is returned. It does not instantly move existing connections.
Reserve address capacity for scaling and check cross-AZ dependencies when placing resources.

## 3.5 Ingest and transform at the required speed

| Requirement | Candidate design |
|---|---|
| Periodic transfer of files from an existing file store | DataSync for supported sources and destinations, or Transfer Family when partners require a supported managed transfer protocol. |
| Database changes with minimal downtime | DMS full load and CDC, with monitoring for source logging and lag. |
| Live retained stream and multiple consumers | Kinesis Data Streams or MSK. Size by write and read demand, retention, and ordering constraints. |
| Managed buffered delivery into a supported destination | Data Firehose. Compare buffer delay and transformation features with the freshness target. |
| Prepare a data lake | S3 with Glue cataloging and ETL, suitable table and file formats, and Lake Formation for supported governance paths. |
| Query and visualize | Athena for ad hoc SQL on lake data, Redshift for warehouse workloads, and AWS BI tools where appropriate. |

**Worked example.** Five consumers need to replay events for an hour, and analysts need
queryable files. Use a retained stream for independent consumers and buffer delivery to S3
for analytics. Convert raw CSV or JSON to columnar files with Glue when it reduces scan work.
Choose partition keys from query predicates and compact tiny files. Investigate source lag,
consumer lag, and file processing lag independently.
[Data engineering decision guide](../data-engineering.md)

??? question "Practice — What bottleneck remains after scaling compute?"
    The API scales horizontally, but database connection errors and read latency increase.
    Which evidence changes your design?

    Check connection counts, pool size per replica, query plans, lock waits, and replica
    lag. A proxy or bounded pools address connection pressure. Query optimization,
    caching, or read replicas address different bottlenecks.

??? question "Practice — CloudFront or Global Accelerator?"
    One workload serves cacheable product images. Another needs static entry IPs and lower
    global path variability for a non-HTTP TCP protocol. What fits each?

    CloudFront fits cached HTTP assets. Global Accelerator fits the global TCP path when its
    supported endpoints and routing meet the requirements.

## Related

- [SAA-C03 study plan](../solutions-architect-associate.md)
- [Cost optimization decisions](cost.md)
