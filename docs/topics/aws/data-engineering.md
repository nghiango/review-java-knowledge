# AWS Data Engineering for DEA-C01

The AWS Certified Data Engineer – Associate exam asks how to ingest, store, operate, and govern data on AWS. Use the four domains below to study service choices and their failure modes. The weights are shares of scored content. AWS can revise the exam scope, so check the official guide for your exam date. [AWS certification page](https://aws.amazon.com/vi/certification/certified-data-engineer-associate/) · [DEA-C01 exam guide](https://docs.aws.amazon.com/aws-certification/latest/data-engineer-associate-01/data-engineer-associate-01.html)

| Exam domain | Weight | Practice goal |
|---|---:|---|
| [1. Data ingestion and transformation](#1-data-ingestion-and-transformation) | 34% | Ingest batch and streaming data, transform it, and recover safely from retries. |
| [2. Data store management](#2-data-store-management) | 26% | Choose a store, model the data, register its metadata, and manage retention. |
| [3. Data operations and support](#3-data-operations-and-support) | 22% | Automate, query, diagnose, and validate a pipeline. |
| [4. Data security and governance](#4-data-security-and-governance) | 18% | Grant and audit access, protect sensitive data, and manage sharing. |

**Deep-dive study route:** [Glue and Spark](#15-glue-and-spark-understand-what-each-layer-does)
→ [bookmarks and CDC](#16-bookmarks-cdc-and-replay-are-different-guarantees)
→ [streaming failures](#17-streaming-decisions-and-failure-boundaries)
→ [Athena layout](#25-s3-and-athena-optimize-what-the-query-must-read)
→ [Iceberg](#26-iceberg-is-a-table-format-not-a-file-codec)
→ [Redshift](#27-redshift-load-distribute-and-diagnose)
→ [recovery](#35-recover-a-pipeline-without-publishing-partial-results)
→ [access diagnosis](#41-trace-access-through-identity-storage-and-encryption)
→ [practice](#practice-before-the-exam).

## A pipeline to reason about

An online retailer has an existing PostgreSQL orders database, live click events, and daily CSV files from a fulfillment partner. Analysts need next-day sales totals, and operations needs near-real-time click counts. Finance data contains customer email. The design retains raw data for replay and publishes a curated dataset after validation.

```mermaid
flowchart LR
    Orders["PostgreSQL orders"] --> DMS["DMS full load and CDC"]
    Partner["Partner daily CSV"] --> Transfer["Transfer Family / S3 upload"]
    Clicks["Click events"] --> KDS["Kinesis Data Streams"]
    KDS --> Flink["Managed Service for Apache Flink"]
    Flink --> Ops["Live aggregates"]
    KDS --> Firehose["Amazon Data Firehose"]
    DMS --> Raw["S3 raw"]
    Transfer --> Raw
    Firehose --> Raw
    Raw --> Glue["Glue ETL and quality checks"]
    Glue --> Curated["S3 curated Parquet"]
    Glue --> Reject["Restricted quarantine"]
    Curated --> Athena["Athena exploration"]
    Curated --> Redshift["Redshift reporting"]
    Catalog["Glue Data Catalog and Lake Formation grants"] -.-> Athena
    Catalog -.-> Redshift
```

The catalog and governance layer applies to supported catalog-based reads, such as Athena and Redshift Spectrum. A native Redshift table loaded from S3 has its own database permissions.

## 1. Data ingestion and transformation

### 1.1 Choose an ingestion path

| Requirement | Start with | Decision to explain |
|---|---|---|
| Scheduled partner files or application exports | S3 landing prefix, AWS Transfer Family for SFTP, Amazon AppFlow for a supported SaaS connector | Track completed delivery with a manifest or deterministic batch ID. A file arrival is an event, while a manifest can prove the batch is complete. |
| Existing database rows plus ongoing changes | AWS DMS full load and change data capture (CDC) | Enable the required source logging and monitor replication lag. Retain change identity and source ordering to apply inserts, updates, and deletes correctly. |
| Multiple consumers need independent replay of live events | Kinesis Data Streams or Amazon MSK | Kinesis shards and Kafka partitions define throughput and ordering boundaries. Choose MSK for Kafka compatibility and an existing Kafka ecosystem. |
| Buffered delivery into a supported destination | Amazon Data Firehose | Buffering trades freshness for delivery efficiency. Use a stream upstream when independent consumers need replay. |
| React to DynamoDB item changes | DynamoDB Streams and Lambda | Process batches idempotently. Treat this stream as a bounded change log and plan recovery for records outside retention. |
| Poll a paginated data API | Scheduled Lambda for short calls or an orchestrated job for longer extraction | Checkpoint the cursor after durable writes. Bound retries, respect `429` and `Retry-After`, and separate an exhausted retry from a successful empty page. |

**Worked stream example.** Partition order events by order ID when consumers need per-order ordering. One very busy key can overload its shard or partition while others are idle. If the consumer only needs per-event processing, use a more evenly distributed key. If ordering matters, preserve the ordering boundary and redesign the hot aggregate instead. For Lambda consuming Kinesis, monitor iterator age, cap retries or record age, and account for failed records and partial batches. Keep a separate S3 archive if backfills need a longer horizon than stream retention.

For Kinesis, compare on-demand capacity with managing provisioned shards. Scaling the stream
and increasing a consumer's read isolation solve different bottlenecks. Standard consumers
share shard read throughput. Enhanced fan-out gives a registered consumer dedicated read
throughput per shard. Multiple producers can publish to the same stream, while independent
consumers maintain their own progress. A stream retention policy determines how far back they
can restart.

For private JDBC sources, configure routing, DNS, security groups, and a Glue connection as appropriate. Limit the source allowlist to the required connector or controlled egress IP. Cap parallel reads to protect the database. Load incrementally using a reliable source cursor or use CDC when deletes and updates must be captured.

[Official domain 1 tasks](https://docs.aws.amazon.com/aws-certification/latest/data-engineer-associate-01/data-engineer-associate-01-domain1.html)

### 1.2 Transform data where the workload fits

- **Glue Spark ETL** handles managed distributed joins, cleaning, and CSV-to-Parquet conversion. **Amazon EMR** gives more control over Spark and ecosystem frameworks, with deployment choices that change how much infrastructure you manage.
- **Redshift SQL** is a natural ELT choice when data is already in the warehouse. **Lambda** fits short, bounded enrichment or event routing. Use ECS or EKS for containerized processing when it needs a custom runtime or resource profile.
- **Managed Service for Apache Flink** supports stateful stream processing such as time windows and aggregates. A stateless transform can normalize one record independently. Stateful processing needs a policy for checkpoint recovery and late arrivals.
- **API Gateway and Lambda** can expose a bounded lookup or a job submission API. Submit slow exports asynchronously and provide a status or result location. **Amazon Bedrock** can enrich unstructured records, such as extracting reason codes from notes. Define a schema, validate outputs, and account for sensitive inputs, latency, and cost.

**Worked batch example.** Parse CSV with an explicit schema, reject malformed rows, deduplicate by the event ID, join a small product lookup, and write compressed Parquet. Push filters and column selection ahead of the join. If one join key accounts for half the rows, inspect skew before adding workers. A broadcast join can help when the lookup fits safely in executor memory.

### 1.3 Orchestrate and recover

Choose **EventBridge Scheduler** for invoking a workflow on a timetable, **Step Functions** for explicit AWS service steps and retry/catch rules, **Glue workflows** for Glue jobs and crawlers, and **Amazon MWAA** for Airflow DAGs with dependencies and backfill scheduling. S3 notifications can start object-driven work. Filter source prefixes so writing the processed output does not retrigger ingestion.

For the daily export, run **land → transform → validate → publish → notify**. Retry transient calls with bounded backoff and jitter. Quarantine invalid input and notify through SNS. Store a batch key based on the source manifest and destination partition. Publish only after quality checks, using an Iceberg snapshot commit or a staging and publish mechanism appropriate to the selected sink.

A Glue job bookmark tracks eligible input progress. Resetting or rewinding it can replay inputs without removing earlier outputs. For a three-day backfill, use separate staging output and merge on the business key and source version, or deliberately replace the affected partitions after validation. [Glue job bookmarks](https://docs.aws.amazon.com/glue/latest/dg/monitor-continuations.html)

### 1.4 Apply programming and deployment concepts

Version schemas and transformation code in Git. Test parsing, duplicate handling, and late events with small fixtures, then run representative integration and load tests on a staging dataset. Use CloudFormation or CDK for repeatable resources, or SAM to package and deploy serverless components. Give jobs a deployment version and run ID so a bad run can be reproduced.

In Spark, workers process partitions in parallel. Wide operations such as repartition and distributed joins shuffle data across workers. Inspect task duration and memory spill before changing worker size. In Lambda, reserved concurrency can protect downstream capacity, while provisioned concurrency reduces initialization latency. Use temporary local storage for files needed only during execution or EFS for a shared file system. Understand the basic primitives behind the workload, including hash partitioning for routing keys, trees for ordered lookup, and graphs for DAG dependencies.

### 1.5 Glue and Spark — understand what each layer does

| Component | Responsibility | Common mistake |
|---|---|---|
| Glue crawler | Inspects sources and creates or updates catalog metadata according to its configuration | Expecting it to convert CSV into Parquet or validate every business rule |
| Glue Data Catalog | Stores table schemas, locations, and partition metadata | Treating a catalog entry as proof that files match the contract |
| Glue ETL job | Reads, transforms, and writes data | Assuming a successful job means the published dataset is complete |
| DynamicFrame | Glue abstraction that can represent inconsistent record types using choice types | Leaving ambiguous types unresolved before writing a curated schema |
| Spark DataFrame | Schema-based distributed data with Spark SQL transformations and optimization | Converting to a DataFrame without deciding how conflicting source types should be resolved |

**Worked transformation.** A CSV source sends `amount` as text, sometimes containing `unknown`.
Keep the raw record, explicitly parse valid amounts to a decimal type, and send invalid records
to quarantine with a reason. Resolve choice types when using DynamicFrames before conversion.
Do not silently replace invalid amounts with zero: that turns a data failure into plausible revenue.
For curated data, control schema changes rather than allowing a crawler to redefine a contract
whenever one malformed file arrives.

**How Spark gets slow:** transformations are generally lazy until an action requires computation.
A filter can operate within each partition, but a large join or aggregation often needs a
**shuffle**, moving records between executors so matching keys meet. More workers help only if
there is useful parallel work and the source and sink can sustain it.

| Evidence | Likely issue | First intervention | Trade-off |
|---|---|---|---|
| One task runs long after most finish | Skewed join or aggregation key | Measure key frequencies, pre-aggregate, or split hot keys where semantics permit | Splitting keys may need a second aggregation and cannot blindly preserve per-key ordering |
| Many tasks spill to disk | Working sets exceed executor memory | Project/filter earlier, inspect join strategy and partition sizes | Larger workers cost more and do not remove unnecessary data movement |
| Millions of tiny input/output files | Scheduling and metadata overhead | Compact files and choose a sensible output partition count | Compaction consumes compute and delays availability |
| Driver runs out of memory | Large `collect()` or oversized metadata/result set | Keep processing distributed and bound driver-side results | Distributed processing requires a suitable output sink |
| Lookup join causes large shuffle | Small dimension joined as a distributed table | Consider a broadcast join after measuring dimension size | Each executor needs memory for the broadcast side |

Use `repartition` when redistributing work justifies a shuffle. Reducing partition count with
`coalesce` can avoid a full shuffle but can also leave too little parallelism. Neither is a
universal fix. Compare the Spark plan/UI, task-duration distribution, shuffle bytes, spill,
output file counts, and total runtime on the **same input**.

### 1.6 Bookmarks, CDC, and replay are different guarantees

**A bookmark is input progress, not a transaction spanning input and output.** For supported
Glue sources, enable bookmarks and preserve the source's `transformation_ctx` identity. Initialize
and commit the Glue job's bookmark state correctly. S3 bookmark processing uses object
last-modified information; rewriting an object can make it eligible again. JDBC bookmark keys
must meet the connector's ordering requirements. Bookmarks do not infer arbitrary deletes from a
source table.

**Failure schedule:** a job writes output, then fails before committing its bookmark. A retry
reads the input again. An append-only target now contains duplicates. Resetting or rewinding a
bookmark also does **not** delete old target output.

**Fix:** retain immutable raw inputs, identify the batch and record deterministically, and use
an idempotent target operation. Options include a transactional merge into a table format or
warehouse, or validated partition replacement with a reader-safe publication strategy. A
bookmark reduces work; the sink strategy protects correctness. Preserve an earlier published
version until the replacement is ready.

**CDC example:** order 42 has source versions 10 (`CREATED`), 11 (`PAID`), and 12 (`DELETED`).
Replaying version 10 after 11 must not restore the older state. Deduplicate changes and compare
a reliable source ordering token, not ingestion time. Apply delete events and retain enough
version/tombstone information to prevent late older events from resurrecting deleted rows.
For DMS, monitor source and target CDC latency, inspect task/table errors, and verify source log
retention. A lagging task whose required logs have expired may need a controlled reload, not
merely more retries.

References: [Glue bookmarks](https://docs.aws.amazon.com/glue/latest/dg/monitor-continuations.html)
· [Bookmark initialization and transformation context](https://docs.aws.amazon.com/glue/latest/dg/programming-etl-connect-bookmarks.html)

### 1.7 Streaming decisions and failure boundaries

| Choice | Choose it when | Do not assume |
|---|---|---|
| Kinesis Data Streams | Independent consumers need positions, retention, and replay on an AWS-managed stream | On-demand capacity eliminates hot keys or downstream bottlenecks |
| Amazon Data Firehose | Managed buffered delivery to supported destinations is the primary requirement | It is a general-purpose consumer-managed replay log |
| Amazon MSK | Kafka APIs, consumer groups, and Kafka ecosystem compatibility matter | Managed brokers remove partition, lag, and consumer-design decisions |
| Managed Service for Apache Flink | Stateful windows, event-time processing, and continuous aggregates are needed | A checkpoint alone makes an arbitrary external API call exactly once |

**Separate three clocks:** event time is when the business event happened, ingestion time is
when it entered the pipeline, and processing time is when a worker handled it. A late click
belongs to its event-time window according to the reporting contract. Watermarks represent
progress in event time; define allowed lateness and whether late records update an aggregate,
go to a correction stream, or are rejected. A checkpoint restores processing state. End-to-end
exactly-once behavior additionally depends on source replay and the sink's commit/idempotency
capabilities.

**Lambda/Kinesis batch example:** records 101–105 arrive. Record 103 fails, but 104 and 105 have
already produced side effects. With `ReportBatchItemFailures` enabled on the event source mapping,
report 103 as failed. Lambda uses the lowest failed sequence number as the retry checkpoint,
so 104 and 105 can run again too. Make their writes idempotent. Returning a partial-failure body
without enabling the mapping feature does not activate this behavior. Choose bounded retry and
record-age settings, and configure a supported on-failure destination to retain failure evidence.
If strict business ordering matters, do not perform later side effects before resolving an earlier
failed event merely because the batch handler can continue.

**Diagnosis order:** check producer throttling and per-shard load, then consumer lag/errors,
then sink latency. Enhanced fan-out addresses shared consumer read throughput, not a hot producer
key. More consumers do not fix a sink that cannot keep up. Firehose buffering settings trade
freshness against delivery/file efficiency, with behavior depending on the destination; monitor
delivery freshness, errors, and backup/error output rather than assuming immediate arrival.

Reference: [Lambda/Kinesis partial batch responses](https://docs.aws.amazon.com/lambda/latest/dg/services-kinesis-batchfailurereporting.html)

## 2. Data store management

### 2.1 Match the store to the access pattern

| Query or workload | Service or pattern | Why |
|---|---|---|
| Query distributed files occasionally | S3 + Athena | Serverless SQL over files. Partition pruning, file layout, and selected columns affect scan cost. |
| Repeated analytical joins and managed BI workloads | Redshift | Warehouse execution and workload controls. Choose Serverless or provisioned capacity based on measured workload. |
| Transactional order updates and relational constraints | RDS or Aurora | OLTP transactions, indexes, and relational modeling. |
| High-throughput lookups with known key patterns | DynamoDB | Design partition and sort keys around reads and writes. Add a GSI for a separate lookup pattern and account for hot keys and index cost. |
| Low-latency in-memory key/value access | MemoryDB | Use when the access pattern needs a durable in-memory data store. |
| Shared lake tables with updates, deletes, or snapshot reads | Apache Iceberg on S3 | A table format supplies metadata and snapshot commits. Use a supported catalog and engine, and plan compaction and snapshot cleanup. |
| Search by semantic similarity | Supported vector store such as Aurora PostgreSQL with pgvector | Embeddings are numeric representations. HNSW uses a graph and can trade memory and build time for search speed. IVF groups vectors into lists. Compare recall, query latency, and index maintenance on representative data. |

Redshift **COPY** loads data from S3 and **UNLOAD** exports query results to S3. **Spectrum** queries external lake tables, **federated queries** can read supported operational databases, and **materialized views** store results that must be refreshed. For repeatable high-load BI, decide which data to load or precompute. Monitor locks and long transactions when loaders and readers contend.

### 2.2 Catalog data and partitions

The **Glue Data Catalog** stores technical metadata such as schemas, table locations, and partitions. A crawler can discover new data and register metadata, while explicit schema definitions and partition registration give predictable results for curated outputs. A crawler has a runtime identity and may need a connection for a private source. Partition projection derives Athena partitions from rules when the layout is predictable. For Iceberg, use the table's metadata and partition specifications.

A **business catalog** such as Amazon SageMaker Catalog adds discovery, ownership, and publishing for consumers. Lineage traces a dataset from source through code version and transformations to downstream outputs. A catalog entry answers where data is. Lineage helps explain which reports a source change can affect.

### 2.3 Manage retention and recovery

Distinguish **S3 Lifecycle transition** to cheaper storage from **expiration**. Include minimum storage duration, retrieval cost, and restore time in archive decisions. In versioned buckets, current-object expiration and noncurrent-version cleanup are separate. DynamoDB TTL is asynchronous, so filter logically expired items at read time when timing matters.

Define retention separately for raw, curated, quarantine, and query results. For an approved deletion, check replicas, versions, exports, backups, and table snapshots against the organization's retention and legal-hold policy. Use recovery mechanisms such as backups, point-in-time recovery, or replication where supported and test restore. Replication and backups address different failure modes.

### 2.4 Design analytical models and evolve schemas

Define **grain** first. An order-line fact table has one row per order line and joins to dimensions such as product and date. Use a Type 1 dimension update when only the current value matters, or Type 2 rows with effective dates when historical reports must reflect the earlier value. In Redshift, sort keys and distribution affect pruning and data movement, and automatic optimization can help. In DynamoDB, start from key access patterns. In the lake, align partitioning, compression, and file size with query patterns.

Add backward-compatible fields with a documented default or nullable behavior. For breaking changes, publish a versioned contract and migrate consumers before retiring the old schema. Validate type changes across writers, files, and query engines. DMS Schema Conversion or AWS SCT can help assess and convert heterogeneous database schemas. Review objects that require manual conversion and verify data after migration. Vectorization turns input into embeddings using a consistent model. Model changes can require re-embedding and index rebuilds. A Bedrock knowledge base is one example that combines embeddings, retrieval, and source data.

**Worked storage example.** With 30 daily partitions of 10 GB each, a one-day query with a usable partition predicate reads from at most 10 GB of partition data instead of considering all 300 GB. Columnar reads can reduce bytes further. Partition by date for daily filters. Partitioning by every order ID would create many tiny files and metadata overhead. Compare actual Athena bytes scanned for the same result before and after the change. [Athena data layout and optimization](https://docs.aws.amazon.com/athena/latest/ug/performance-tuning-data-optimization-techniques.html) · [Official domain 2 tasks](https://docs.aws.amazon.com/aws-certification/latest/data-engineer-associate-01/data-engineer-associate-01-domain2.html)

### 2.5 S3 and Athena — optimize what the query must read

| Mechanism | What it changes | Failure or limitation |
|---|---|---|
| CSV/JSON to Parquet or ORC | Columnar layout lets engines read selected columns and use file statistics | Conversion costs compute, and incompatible types still require a schema decision |
| Compression | Reduces stored and transferred bytes | Codec/splittability affects parallel reads, especially for large text files |
| Partition pruning | Avoids irrelevant partition locations | A query without a usable partition predicate can still scan broadly |
| Partition projection | Athena derives partition values/locations from configured rules rather than enumerating catalog partitions | It does not create files, and sparse combinations can cause many empty S3 lookups |
| Compaction | Replaces many small files with fewer appropriately sized ones | Rewriting data costs money and needs safe publication/concurrent-writer handling |
| Athena workgroup | Applies query settings, result-location controls, and usage controls | It is not a substitute for data permissions or good query layout |

**Worked cost reasoning:** consider 30 date partitions containing a total of 300 GB of
uncompressed CSV. If data is evenly distributed, a usable one-day predicate limits candidate
input to about 10 GB. Reading two columns from compressed Parquet can reduce scanning further,
but the reduction depends on actual encoding and data. Do not multiply guessed ratios and call
that a measured saving. Compare identical-result queries using actual bytes scanned, runtime,
and the applicable regional pricing. Result reuse can also affect comparisons.

**Failure → fix:** a partitioned table still scans all dates. Inspect the query's predicate,
partition metadata or projection rules, location layout, and engine plan. For a conventional
Hive-style table, filtering only an event timestamp does not necessarily prune a separate date
partition key. Apply a compatible date-partition predicate as well. Do not apply Hive partition
management assumptions to Iceberg tables.

### 2.6 Iceberg is a table format, not a file codec

Parquet describes files. **Iceberg** describes a table's snapshots, data files, schema, and
partition evolution, often with Parquet as its data-file format. A snapshot commit makes a new
metadata-defined table state visible to readers; listing an S3 prefix is not equivalent to
reading that state. Engine/version support determines available writes and maintenance commands.

**Worked correction:** order 42 was published with amount 12.00, then corrected to 10.00.
Appending a second Parquet file to a plain external table can leave both rows visible. A
supported Iceberg merge can replace the logical row, provided the source is deduplicated and
the merge key/version rule is correct. Iceberg does not invent business-key uniqueness or
make non-idempotent transformation logic safe automatically.

Updates and deletes can accumulate delete files and small files. In Athena, **OPTIMIZE**
rewrites eligible Iceberg files for compaction, while **VACUUM** handles snapshot expiration
and orphan-file removal. Retention must accommodate long readers, rollback requirements, and
recovery. Do not independently expire active table files using a generic S3 age rule: file age
does not tell you whether a retained snapshot still references them.

References: [Athena data layout](https://docs.aws.amazon.com/athena/latest/ug/performance-tuning-data-optimization-techniques.html)
· [Iceberg optimization and maintenance](https://docs.aws.amazon.com/athena/latest/ug/querying-iceberg-data-optimization.html)

### 2.7 Redshift — load, distribute, and diagnose

**Worked daily load:** land immutable files in S3, use **COPY** to load a staging table, validate
counts/types/business keys, deduplicate to one applicable source change per key, then merge into
the target with explicit transaction boundaries. Publish the batch as complete only after the
target commit. Use a manifest when the load must reference an exact set of files. Row-by-row
inserts generally waste the warehouse's parallel loading capability.

| Decision | Reasoning | Watch for |
|---|---|---|
| Distribution style/key | Co-locate frequent large joins and spread work evenly, or evaluate AUTO | A popular key can create distribution skew; a bad join layout moves data between nodes |
| ALL distribution | Replicate a suitable small dimension to reduce join movement | Increased storage and load/update work; not suitable for every large table |
| Sort key | Align layout with common filtering/range access for block skipping | It is not an OLTP B-tree index and does not guarantee sorted query output |
| Compression and statistics | Reduce I/O and help the optimizer estimate plans | Stale estimates or unsuitable encoding can waste resources; check automatic maintenance |
| Workload management | Balance queueing, concurrency, and memory between workload classes | More concurrency can reduce resources per query rather than improve throughput |
| Materialized view | Precompute repeated expensive results | Refresh cost, eligibility, and freshness requirements |
| Spectrum versus native tables | Query lake data without loading, or load recurring warehouse workloads | Compare external scan/layout cost with native storage, load, and compute cost |

**Failure → diagnosis → fix:** a previously fast dashboard is slow during ingestion. First
separate queue time from execution time, then inspect locks, query plans, distribution skew,
row estimates, and spills. A COPY failure calls for load-error details such as type, delimiter,
encoding, or column mismatch—not a bigger warehouse. Verify that source data is valid before
allowing errors to be skipped. Check statistics and sort health; use ANALYZE/VACUUM when needed
rather than assuming every load needs manual maintenance.

Redshift primary/foreign key declarations are generally informational rather than enforced
uniqueness/referential checks. Enforce those invariants in loading and quality checks. Use
explicit ordering for deterministic query output regardless of physical sort choices.

References: [Redshift loading best practices](https://docs.aws.amazon.com/redshift/latest/dg/c_loading-data-best-practices.html)
· [Staging-table distribution for merges](https://docs.aws.amazon.com/redshift/latest/dg/merge-create-staging-table.html)
· [Redshift constraint enforcement](https://docs.aws.amazon.com/redshift/latest/dg/t_Defining_constraints.html)

## 3. Data operations and support

### 3.1 Automate and diagnose jobs

Use the SDK with a workload role, bounded timeouts and retries. Record the run ID, source window, deployment version, destination, record counts, and error category. Treat the external API or scheduler as a source of repeated events and propagate the same idempotency key on retries. DataBrew or SageMaker Unified Studio can help profile and prepare datasets. Use Step Functions execution history or MWAA task logs to find the first failing step before rerunning dependencies.

| Symptom | Look at | Action |
|---|---|---|
| Click counts fall behind | Kinesis iterator age, Lambda errors and throttles, or Flink checkpoint and processing metrics | Separate producer throttling, consumer errors, and insufficient downstream capacity before increasing concurrency. |
| Glue runtime doubles | Spark task durations, shuffle, spills, and partition/file counts | Look for a skewed key, too many files, or a plan change. Compare the same input after tuning. |
| Athena cost increases without more queries | Workgroup/query bytes scanned and the query plan | Check partition filters, column selection, compression, and file layout. Use workgroup controls to bound scans where appropriate. |
| Yesterday's dataset is missing one partner file | Completeness manifest, S3 arrival time, and workflow history | Recover only the affected batch and confirm freshness and totals after publishing. |

### 3.2 Analyze and verify results

Use **Athena** for ad hoc SQL or Spark notebook exploration and **Redshift** for warehouse SQL and maintained views. Use **QuickSight** for BI dashboards. Serverless can reduce idle capacity management for variable demand. Provisioned capacity can give predictable control under sustained load. Compare complete workload cost and concurrency behavior.

For daily sales, aggregate order lines by business date and category. Calculate a seven-day rolling average after generating one row per day, including zero-sales days when the business definition requires them. Pivot categories into columns only when reports need a stable set of categories. Reconcile the result against the input manifest, source control totals, and expected currency handling.

### 3.3 Distinguish metrics, logs, and audit evidence

CloudWatch metrics and alarms answer how much, how late, and how often. CloudWatch Logs and Logs Insights explain what the application did. CloudTrail records AWS API activity, and data events such as S3 object access must be configured for the desired scope. Use Athena for SQL over archived logs or OpenSearch for interactive log search where appropriate. Alert on freshness and correctness as well as errors. A successful job status can still hide stale inputs.

### 3.4 Gate publication on data quality

Check completeness, uniqueness, validity, referential integrity, freshness, and reconciliation. For the order pipeline, compare the manifest count with accepted plus quarantined plus deliberately dropped duplicate records, and check that each accepted event ID is unique. Keep failure samples in a restricted location and avoid logging customer details. Use Glue Data Quality rules or SQL checks, with thresholds and a documented response.

Random sampling gives a quick overview. Stratified sampling deliberately includes rare categories such as refund records. Run exact checks for invariants such as uniqueness when incorrect publication is costly. Statistical skew in data deserves investigation, and compute skew can require a different partition key, splitting hot keys for aggregations, or broadcasting a small lookup.

[Official domain 3 tasks](https://docs.aws.amazon.com/aws-certification/latest/data-engineer-associate-01/data-engineer-associate-01-domain3.html)

### 3.5 Recover a pipeline without publishing partial results

For the retailer's daily run, store a logical batch ID, source manifest/version, code version,
attempt ID, validation results, and publication status. A retry gets a new attempt ID but
retains the same logical batch identity. Coordinate concurrent attempts so two workers cannot
publish conflicting replacements.

| Stage | Failure | Recovery contract |
|---|---|---|
| Land | Only 8 of 10 expected files arrive | Keep the batch incomplete and alert on freshness; file arrival alone is not batch completion |
| Transform | Executor fails after writing some files | Write attempt-specific staging output, retry within limits, and avoid exposing it as curated data |
| Validate | Accepted + rejected + duplicate counts differ from input | Block publication and investigate missing/double-counted records; retries cannot repair a bad contract |
| Publish | Target commits but workflow loses the success response | Check the target's committed batch/version and retry idempotently; a timeout does not prove rollback |
| Notify | Dataset is committed but notification fails | Retry notification separately using the committed batch ID; do not append the dataset again |

**Step Functions example, expressed as workflow decisions:** validate the manifest, start the
Glue job and wait for completion through a supported integration, evaluate quality results,
then publish and notify. Configure per-task timeouts and finite exponential-backoff retries for
transient failures. Use Catch paths to record the failure and alert. Route bad input to
quarantine rather than retrying it indefinitely. A state-machine retry does not roll back
already-completed external side effects.

An S3 rename is not an atomic directory operation. Copying many objects from staging to a
published prefix can expose a partial dataset. Use a supported transactional table commit,
a warehouse transaction, or a reader-aware metadata publication protocol. The orchestration
engine coordinates steps; the storage design determines atomic visibility.

**Backfill:** fix the transformation, select the affected source dates, write isolated output,
compare counts and totals against expected corrections, then publish only those dates safely.
Coordinate with live ingestion and prevent an older backfill version from overwriting a newer
CDC change. Keep rollback/replay inputs according to retention policy.

### 3.6 SQL reasoning and analytical correctness

| Task | Correctness rule | Trap |
|---|---|---|
| Deduplicate changes | Rank per business key by reliable source version and deterministic tie-breaker, then keep the applicable latest change | Arbitrary `DISTINCT` does not choose the newest business state |
| Compute a running total | Define partition, ordering, and window frame explicitly | Duplicate sort values can change results under a default RANGE frame |
| Seven-day average | Establish the daily grain and calendar, then define missing-day treatment | Seven rows are not seven days if days are absent |
| Join facts to dimensions | Verify dimension key uniqueness and intended temporal match | A many-to-many join can multiply revenue without an SQL error |
| Type 2 dimension | Assign a surrogate key to each version and use nonoverlapping effective intervals | Joining historical facts to the current dimension row rewrites history |
| Handle money and time | Use suitable decimal precision and a defined business timezone | Floating-point sums and UTC/business-date mismatches cause reconciliation drift |

**Worked Type 2 example:** customer C7 moves from north to south effective March 10. Keep two
dimension versions with intervals ending and starting at March 10, using a consistent exclusive
end boundary. A March 9 sale maps to north; a March 11 sale maps to south. A late-arriving March 9
sale must use the event's effective date, not today's customer region. If history arrives late,
define how unknown dimension references are repaired.

For the running retailer lab, input has six rows: four accepted unique rows, one duplicate,
and one rejected negative amount. The control equation is **6 = 4 + 1 + 1**. Revenue totals are
20.00 and 10.00 by day. Define categories as mutually exclusive so a rejected duplicate is not
counted twice. Passing row counts alone does not prove revenue or key uniqueness is correct.
See [relational modeling and SQL](../database-sql/concepts.md) for the canonical SQL foundations.

## 4. Data security and governance

| Control plane | Recommended reasoning |
|---|---|
| Identity | Use workforce federation and short-lived roles. Give jobs separate workload roles. Store and rotate database credentials in Secrets Manager where appropriate. Use Systems Manager Parameter Store for configuration and suitable secrets depending on rotation and access needs. |
| Network | Limit security group access, choose private endpoints where appropriate, and test DNS and routing. An endpoint policy can restrict calls through that endpoint. IAM and resource policy evaluation still applies. |
| Data access | Use IAM for AWS API permissions, Lake Formation for fine-grained access through supported catalog integrations, and database grants for native warehouse objects. Scope S3 access points and bucket permissions where appropriate. Use role grants, LF-tags, or IAM ABAC when the attributes reflect the access policy. |
| Encryption and masking | Use TLS in transit and suitable encryption at rest. For cross-account SSE-KMS, verify both the calling principal's permissions and the customer-managed key policy or grant, as well as S3 permissions. Mask, tokenize, or remove sensitive columns in shared output according to the data policy. |
| Audit | Capture required management and data events, centralize logs with restricted access and retention, and correlate operation, principal, resource, and run ID. Separate pipeline logs from access evidence. |
| Governance | Assign owners, classify sensitive data, and define retention and approval workflows. SageMaker Unified Studio domains, domain units, and projects organize work and delegation. DataZone or catalog workflows support discovery and subscription, and Amazon Macie can help discover sensitive data in S3. |

**Worked access example.** A finance analyst can query sales totals by country. Keep raw PII in a restricted prefix and grant the consumer access to a curated table or filtered view without email. Scope the analyst's Athena workgroup and query result location, and verify direct S3 access cannot bypass the data-sharing policy. This prevents broad bucket access from undoing column restrictions. Test the analyst role, the pipeline execution role, and a denied role separately. For cross-account failures, begin with the actual principal and action, then inspect the identity policy, resource grants, and KMS permissions. [Lake Formation permissions reference](https://docs.aws.amazon.com/lake-formation/latest/dg/permissions-reference.html) · [Official domain 4 tasks](https://docs.aws.amazon.com/aws-certification/latest/data-engineer-associate-01/data-engineer-associate-01-domain4.html)

Use **AWS Config** to examine resource configuration history and **CloudTrail** to identify
which principal made an API call. CloudTrail Lake can query collected events when available in
the account. An organization can also centralize trail logs in S3 and query them with Athena.
For warehouse sharing, compare Redshift data sharing and controlled export. Sharing can expose
selected live datasets to authorized consumers, while exports create additional copies to govern.
For data sovereignty, validate the allowed Regions for ingestion, replication, backup, and
export. Test preventive controls and check actual destinations. For an audit, collect the event
source, identity, action, resource, result, and time range, then retain the evidence in an
appropriately restricted location.

### 4.1 Trace access through identity, storage, and encryption

**Worked cross-account read:** a Glue execution role in account B reads an SSE-KMS-encrypted
raw object owned by account A. Establish which role session actually makes the request. The
cross-account authorization path needs suitable caller permissions and resource-owner grants,
including S3 access and authorization to use the customer-managed KMS key. Also examine explicit
denies in applicable policies, organization controls, permissions boundaries, session policies,
and endpoint policies. An allow in one layer does not override a deny elsewhere.

| Symptom | Inspect first | Why a tempting fix is wrong |
|---|---|---|
| S3 access denied on a known object | Actual principal, object ARN/prefix, identity/bucket policy, ownership, applicable denies | Granting broad KMS access cannot grant `s3:GetObject` |
| Encrypted object cannot be decrypted | Key ARN/Region, caller KMS permissions, key policy/grants and conditions | S3 read permission does not by itself authorize decryption |
| Athena can start a query but cannot return results | Source authorization and separate query-result S3/KMS permissions | Allowing only the source prefix ignores the result write/read path |
| Glue connection times out | DNS, routes/endpoints, security groups, connector and credentials | Adding administrator permissions does not repair missing network connectivity |
| A governed table denies a column | Lake Formation grants/filters and the engine's supported integration | Disabling governance or granting raw-bucket access defeats the restriction |

Separate **listing** from **reading**: `s3:ListBucket` applies to the bucket resource, while
`s3:GetObject` applies to object resources. A caller may read a known permitted key without
permission to list the entire bucket. Separate permission to use a KMS key for cryptographic
operations from permission to administer it. Avoid broad grants as a debugging shortcut.

### 4.2 Lake Formation controls an access path, not every copy

Lake Formation can authorize a supported query engine and vend temporary credentials for
registered storage. Fine-grained enforcement depends on the selected engine, table type, and
integration. Registering a location alone does not make every existing IAM access path disappear;
review legacy grants and hybrid-access configuration as part of a migration.

**Broken policy:** the finance analyst has column-limited table access but also unrestricted
raw S3 reads. They can bypass the governed query and read email from the files.

**Correct boundary:** grant only the required governed access, restrict direct raw-object and
KMS access, and separately control query results and exports. Test as the actual analyst role,
not as an administrator. A saved result or exported CSV is another data copy whose access and
retention must be governed. Catalog metadata access, data-location permissions, and permission
to query rows/columns are related but not interchangeable.

**Evidence to retain:** approved principal, dataset/classification, grants, successful permitted
query, denied sensitive-column/raw-path tests, and relevant audit events. Macie finding PII is
detection, not automatic masking or revocation. CloudTrail audit evidence is also different from
an application log saying a job succeeded.

Reference: [Lake Formation storage access and credential vending](https://docs.aws.amazon.com/lake-formation/latest/dg/storage-permissions.html)

## Practice before the exam

!!! note "Study material, not a certification guarantee"
    The walkthroughs are illustrative designs. The labs below are proposed sandbox exercises,
    not deployments executed or benchmarked by this repository. Expected outcomes are acceptance
    criteria, not measured AWS results. Check current exam scope, engine support, quotas, and
    regional pricing. Budget alerts notify you; they do not automatically cap spending.

### Hands-on lab — Land, validate, and query order data

Use a sandbox AWS account and synthetic data. Set a budget alert and clean up stored data and job resources after the lab.

1. Create separate S3 prefixes for raw data, curated data, rejected data, and Athena results. Upload two dated CSV batches with fields `event_id`, `order_id`, `amount`, and `customer_email`. For day one, use E1 with 12.00, E2 with 8.00, an exact repeat of E1, and E3 with −5.00. For day two, use E4 with 9.50 and E5 with 0.50. Assign synthetic order IDs and email addresses. The lab defines amounts as nonnegative.
2. Use a Glue crawler or explicit table metadata to register the input. Configure a Glue job to write Parquet partitioned by business date. Exclude customer email from curated output and retain invalid rows under the restricted rejection prefix. Define how duplicates are counted or dropped.
3. In Athena, group sales by business date and expect 20.00 on day one and 10.00 on day two. Expect four accepted rows, one duplicate, and one rejection across both days. Compare bytes scanned for a date-filtered query with the unfiltered query. Inspect the job logs and confirm the duplicate and rejected record counts.
4. Rerun one date. Verify unchanged totals and confirm that failed validation cannot publish a partial batch. Grant an analyst access to the curated table and test denial on the raw data and rejection prefixes.
5. Record the flow, identity, query statistics, and failure recovery. Remove temporary test resources, stored versions where applicable, and query results.

### Lab extensions — recovery, streaming, and access boundaries

Keep all fault injection inside an isolated sandbox using synthetic data. Record configuration,
inputs, actual results, and cleanup steps. Do not remove production permissions, keys, or data.

| Exercise | Setup and action | Expected acceptance evidence |
|---|---|---|
| Recover after a partial write | Extend the order lab with attempt-specific staging. Introduce a controlled failure after staging but before publication, then rerun the same logical batch | Curated totals remain unchanged until successful publication; final totals are 20.00 and 10.00 with four unique accepted rows |
| Replay after a bookmark reset | After a successful bookmarked Glue run, reset the sandbox job's bookmark and replay using the chosen idempotent sink strategy | Input is read again, but published row counts and totals do not double; record input progress separately from sink commit status |
| Compare Athena layout | Build CSV and compressed Parquet representations of the same synthetic dataset, partitioned consistently. Compare the same one-day projection query | Identical results; capture bytes scanned and runtime for each. Use enough synthetic data to avoid drawing conclusions from minimum billing granularity or tiny-file overhead |
| Recover a stream batch | Send synthetic events E1–E5 through Kinesis/Lambda to a sink keyed by event ID. Fail E3 once and enable partial-batch reporting | E3 eventually succeeds, later records may be retried, and the sink contains exactly five logical events. Save invocation/attempt counts separately from sink row counts |
| Verify least privilege | Give a sandbox analyst only the designed curated-data access. Test permitted analysis, denied raw/reject reads, and separate result-location access | Authorized query succeeds; sensitive paths are denied through both query and direct-object routes. Retain principal/action/resource evidence |
| Stage a Redshift correction | Load the accepted order rows into staging, validate, then apply a corrected E1 amount of 10.00 once and replay it | Day-one total becomes 18.00, day two stays 10.00, and replay leaves both unchanged. Check duplicate keys explicitly |

A stream exercise can leave chargeable resources running. Disable test mappings/producers and
remove sandbox resources under your account's cleanup procedure. Include staging files, query
results, object versions, and any provisioned warehouse/stream resources in the cleanup inventory.

### Self-check scenarios

??? question "The same batch arrived twice and revenue doubled. Where do you fix it?"
    Make the target write idempotent using the source batch identity and the row key or a controlled partition replacement. A bookmark can reduce repeated reads, but output consistency needs its own write strategy.

??? question "Kinesis consumers fall behind although the total stream throughput looks low. What do you check?"
    Compare throughput and iterator age by shard and look for one disproportionately busy partition key. Check downstream latency and retry behavior as well. A hot key can exhaust an individual shard while aggregate utilization stays low.

??? question "Analysts can query a governed view, but a role can read raw files directly. Which boundary is missing?"
    Restrict direct access to the raw S3 path and verify the raw data's KMS access. Lake Formation grants for an integrated query engine govern that access path. The bucket and IAM policy also govern direct S3 calls.

??? question "A SELECT over Parquet scans most of the lake after a schema change. What do you measure?"
    Inspect the partition predicate, the query plan, and bytes scanned, then compare against the previous schema and query. A change in partition key type or predicate can prevent pruning. A query that reads extra columns or jobs that fragment output files can also increase cost.

### Exam-style decisions — choose before revealing

These are original practice scenarios, not actual AWS exam questions. Select based on the
stated requirements, then explain why the other choices fail.

**1. A Glue job wrote files and failed before saving input progress. Its retry doubled sales.
What addresses the correctness problem?**

- A. Add workers.
- B. Reset the bookmark before every run.
- C. Use stable batch/record identities and an idempotent publication strategy.

??? question "Reveal answer — replay safety"
    **C.** The sink must tolerate input replay. A reduces runtime only if compute is the bottleneck.
    B deliberately rereads input and can increase duplication. A bookmark is not an atomic
    transaction with arbitrary output writes. See [bookmarks and replay](#16-bookmarks-cdc-and-replay-are-different-guarantees).

**2. Two Kinesis consumers compete for shared read throughput. Writes are balanced across shards,
and both sinks have spare capacity. Which change directly addresses their read contention?**

- A. Use enhanced fan-out for the consumers.
- B. Put every event under one partition key.
- C. Increase Firehose buffering time.

??? question "Reveal answer — consumer isolation"
    **A.** Enhanced fan-out supplies dedicated per-consumer read throughput per shard. B creates
    a hot-key risk and does not isolate readers. C changes a delivery buffering concern, not the
    two consumers' read allocation. This answer would change if the actual bottleneck were the sink.

**3. A Spark job has 199 short tasks and one task taking most of the run. A single customer owns
half the records. What is the best first investigation?**

- A. Double every worker's memory without inspecting the plan.
- B. Inspect key distribution and shuffle, then choose a skew-aware strategy.
- C. Collapse output to one partition before the join.

??? question "Reveal answer — skew"
    **B.** The evidence suggests skew, so first confirm which stage/key dominates. A may help
    spills but does not necessarily divide the hot task. C reduces parallelism. Salting,
    pre-aggregation, or a suitable broadcast join are workload-dependent fixes, not defaults.

**4. An Athena external table has date partitions but a query filters only a timestamp column.
The scan remains large. What should you check first?**

- A. Whether a compatible predicate prunes the actual date partition key.
- B. Whether the analyst has a larger IAM policy.
- C. Whether S3 Lifecycle moves the objects to archive storage.

??? question "Reveal answer — pruning"
    **A.** Check predicate, metadata/layout, and query plan. B does not optimize scanning.
    C changes storage availability/cost and can make interactive access unsuitable. Parquet and
    compression help I/O, but neither guarantees partition pruning.

**5. An SSE-KMS object in another account has an S3 read grant, yet the permitted reader cannot
decrypt it. Which missing authorization is most relevant?**

- A. Permission to administer all KMS keys.
- B. Appropriate decrypt authorization for the actual caller and customer-managed key.
- C. Public read access on the bucket.

??? question "Reveal answer — layered authorization"
    **B.** Inspect caller KMS permission, key policy/grants and applicable conditions/denies.
    A is excessive and key administration is not the same as cryptographic use. C neither solves
    the key authorization correctly nor preserves private data access.

**6. A Redshift COPY fails because one file contains text in a decimal column. What comes first?**

- A. Add warehouse capacity.
- B. Declare a primary key.
- C. Inspect load errors and quarantine or correct invalid input against the schema contract.

??? question "Reveal answer — loading failures"
    **C.** Neither capacity nor an informational key constraint repairs an invalid value.
    Silently skipping errors can publish incomplete revenue. Reconcile staging before merging,
    and define an explicit policy for rejected rows.

**7. A backfill replays an older update after a newer delete for the same order. How do you
prevent the deleted row from reappearing?**

- A. Apply whichever event arrived last at the sink.
- B. Preserve reliable source ordering and deletion/version state when applying changes.
- C. Deduplicate only identical payloads.

??? question "Reveal answer — CDC ordering"
    **B.** Arrival order is not necessarily source order. A can resurrect the row, and C misses
    different versions of the same business key. Define how long tombstone/version state must
    remain available relative to replay and late-arrival horizons.

**8. An Iceberg table must retain seven days of rollback history. Which maintenance design fits?**

- A. Delete every S3 data file more than one day old.
- B. Compact files and expire snapshots using supported table-aware operations with suitable retention.
- C. Run a Glue crawler to remove obsolete snapshots.

??? question "Reveal answer — table-aware maintenance"
    **B.** Compaction and snapshot cleanup solve different problems. Retention must protect the
    required history and active readers. A can delete files still referenced by valid snapshots.
    C discovers metadata and is not the table's snapshot-maintenance mechanism.

### Readiness checklist

- Explain a service choice from latency, ordering, replay, access pattern, cost, and operational constraints—not merely its name.
- Trace a record from source to published output and identify the checkpoint, deduplication key, transaction/commit boundary, and recovery path.
- Diagnose hot keys, Spark skew, warehouse queueing, scan amplification, schema mismatch, and permission failures from the evidence.
- Complete the sandbox exercises and keep actual results distinct from expected outcomes.
- Compare your preparation with every task statement and the current in-scope services in the official guide; this page is not an exhaustive exam specification.
- Use official practice material to identify weak domains. These eight questions and four self-checks do not establish exam readiness or predict a passing score.

## Related

- [AWS backend architecture concepts](concepts.md)
- [AWS messaging and event delivery](../aws-messaging/concepts.md)
- [Data modeling and SQL](../database-sql/concepts.md)
- [AWS certification exam guide and service scope](https://docs.aws.amazon.com/aws-certification/latest/data-engineer-associate-01/data-engineer-associate-01.html)
