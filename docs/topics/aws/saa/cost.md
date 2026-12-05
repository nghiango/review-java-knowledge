# SAA-C03 Domain 4 — Cost optimization

This domain represents **20%** of scored content. Optimize the total cost of a workload
subject to its availability, security, and latency requirements. Check current prices,
billing dimensions, and eligibility in the target Region when making a real decision.
[Official domain 4 objectives](https://docs.aws.amazon.com/aws-certification/latest/solutions-architect-associate-03/solutions-architect-associate-03-domain4.html)

## 4.1 Storage — model the full lifecycle

| Access pattern | Candidates | Compare |
|---|---|---|
| Frequent and unpredictable reads | S3 Standard or Intelligent-Tiering where it fits | Storage, request and monitoring charges, retrieval behavior, minimum sizes/durations where relevant. |
| Infrequent data needing quick access | Suitable infrequent-access or instant-retrieval storage class | Per-GB retrieval, minimum duration, availability requirements, and recovery traffic. |
| Archives rarely restored and willing to wait | S3 Glacier Flexible Retrieval or Deep Archive as appropriate | Restore time, cost, minimum storage duration, retention, and setup of the restore. |
| Versioned bucket grows unexpectedly | Lifecycle rules for current and noncurrent data as needed | Old versions, delete markers, incomplete multipart uploads, and retention constraints. |
| Overprovisioned block or shared file storage | Right-size EBS throughput/IOPS and capacity, or evaluate suitable EFS/FSx policies | Real utilization, restore needs, storage modes, and performance constraints. |

A lower storage price can lose once reads, transitions, minimum billable duration, and
restore operations are included. Consider batch uploads or compaction for tiny objects if
request cost and downstream scans dominate. S3 Requester Pays shifts eligible charges to
requesters and changes how access is made. Verify that this fits the data sharing agreement.

## 4.2 Compute — right-size before committing

| Option | Use when | Common cost mistake |
|---|---|---|
| On-Demand | Load is new, fluctuating, or uncertain | Paying for long idle time with no scaling plan. |
| Savings Plans | A measurable baseline can support a usage commitment | Committing against peak rather than baseline or assuming a discount reserves capacity. |
| Reserved Instances | Eligible steady workloads where the reservation attributes fit | Confusing discount eligibility with capacity availability. Check the product and scope. |
| Spot | Work can tolerate interruption and resume safely | Putting an availability-critical tier entirely on capacity it cannot reliably replace. |
| Scheduled or event-driven compute | Idle time dominates and startup time meets requirements | Ignoring request, duration, startup, or downstream transfer costs. |

Compare instance families with metrics rather than choosing based on CPU percentage alone.
Memory, throughput, licenses, and I/O can dominate. For eligible workloads consider
rightsizing or architecture changes, where migration effort is accounted for. EC2 hibernation
may preserve memory state for compatible instances. Persistent storage can still incur charges.
For a hybrid latency or locality requirement, evaluate services such as Outposts against
the cost of keeping compute and support near the workload.

## 4.3 Databases — fit cost to the workload shape

Separate write pressure, read pressure, storage growth, I/O, backup retention, and connection
count. Compare serverless and provisioned database options using demand duration and minimum
capacity. For DynamoDB, compare on-demand and provisioned capacity against measured usage
and unpredictability. For Aurora or RDS, compare instance, storage, I/O, backup, and replica
costs. Before adding replicas or a cache, measure whether an index or query rewrite meets the
need. If adding a cache, include invalidation and operation costs. For data migration, budget
for overlap, schema conversion, validation, and running both systems during cutover.

**Worked capacity decision.** A database has high CPU during one daily reporting window.
Moving lag-tolerant reporting to a reader can isolate the write path, but adds steady
capacity. Rewriting a high-scan query or precomputing the report may meet the same objective
at lower cost. Compare query time, transaction latency, data freshness, and monthly spend
under representative load.

## 4.4 Networking — price each hop

| Cost driver | What to compare |
|---|---|
| NAT data processing and fixed charges | Private endpoint routing for supported services. Keep a separate egress design for external traffic. Compare fault tolerance, processing charges, and cross-AZ traffic for NAT placement. |
| Interface endpoint spending | Per-AZ endpoint charges, data processing, usage volume, and operational requirements. Gateway endpoints are a distinct option for supported services. |
| Inter-AZ or inter-Region transfers | Placement, replica strategy, failure tolerance, and charges for each direction and service boundary. |
| Public delivery | CloudFront cache hit ratio, origin requests, internet transfer, and invalidation patterns. Use throttling where appropriate to protect capacity. |
| Hybrid or multi-VPC connectivity | VPN or Direct Connect capacity and availability, Transit Gateway attachments and processing, peering limitations, and data movement. |

**Worked break-even.** In an illustrative model, one path has monthly cost
`40 + 0.045 × GB` and another `65 + 0.010 × GB`. They break even at about **714 GB/month**.
At 1,500 GB, they cost $107.50 and $80 respectively before other charges. These are invented
inputs for practice. A route with lower modeled cost still needs to meet availability
and connectivity requirements. For a real design use the AWS Pricing Calculator and
the service pricing page for each hop. [AWS Pricing Calculator](https://calculator.aws/)

## Investigate cost with the right evidence

- **AWS Budgets** can alert against budget thresholds. Understand any configured actions and
  investigate unexpected charges. A budget alert alone does not cap spending.
- **Cost Explorer** helps group and compare costs over time. **Cost and Usage Report /
  AWS Data Exports** support more detailed line-item analysis. Use cost allocation tags and
  linked-account dimensions that map to your ownership model.
- **AWS Compute Optimizer** can support eligible rightsizing analysis. Compare recommendations
  with workload constraints. Use CloudWatch operational metrics to verify the performance
  impact of a cost change.

??? question "Practice — Lifecycle or request optimization?"
    Objects are tiny and expire after 14 days. The storage bill is low, but request volume is
    high. Should you transition every object to an archive class?

    First compare request overhead and minimum storage duration against the short lifetime.
    Batching or compaction may help when objects can be grouped without violating access
    requirements. Archiving each tiny short-lived object can add transition and minimum
    duration costs.

??? question "Practice — Commitments or resilience?"
    An orders API has a predictable base load and unpredictable peaks. Which capacity should
    you assess for commitment, and what belongs on interruption-tolerant capacity?

    Assess measured baseline usage for a commitment after right-sizing. Keep flexible
    capacity for unpredictable growth. Use Spot for workloads such as restartable queued
    jobs where interruption tolerance is established.

## Related

- [SAA-C03 study plan](../solutions-architect-associate.md)
- [Performance choices](performance.md)
