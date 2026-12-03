# Kubernetes for Spring Boot Services

Kubernetes schedules containers, reconciles declared workloads, and routes traffic to available replicas. For a backend engineer, the practical skill is tracing a change from the Deployment manifest to a running Pod and then to the request path. This topic follows a stateless Spring Boot orders service from release to troubleshooting.

This is a backend-focused guide, not a complete cluster-administrator or certification course.
Start with the lifecycle and routing model, deploy the baseline in section 5, then explore
[scheduling](#6-scheduling-and-failure-domains), [JVM resources](#7-resource-management-and-jvm-failures),
[configuration](#8-configuration-secrets-and-runtime-hardening), [network isolation](#9-security-identity-and-network-isolation),
[storage](#10-storage-and-stateful-workloads), and [incident diagnosis](#12-troubleshoot-by-boundary-not-by-restarting-everything).

!!! note "Example status and safety"
    The manifests and exercises require a sandbox cluster and your own compatible application
    image. Expected outcomes are acceptance criteria, not recorded cluster test results.
    Confirm your context and namespace before any mutation. Do not run node-drain or failure
    experiments against production. Cloud load balancers, volumes, and nodes can incur charges.

Use the [Kubernetes resource kinds guide](resource-kinds.md) to choose the `kind` for a manifest and see how it works with other objects.

## Kubernetes cluster architecture

The **control plane** manages cluster state and makes scheduling and reconciliation decisions. **Worker nodes** run Pods and carry application traffic. Cluster add-ons provide capabilities such as DNS, networking, storage, and external routing. A managed service may operate the control plane for you, while the component relationships stay the same.

```mermaid
flowchart TB
    User["kubectl / CI / GitOps"] -->|"submit or read objects"| API
    subgraph CP["Control plane"]
        API["kube-apiserver"] <-->|"persist cluster state"| ETCD[("etcd")]
        CM["kube-controller-manager"] <-->|"watch objects; reconcile"| API
        SCH["kube-scheduler"] <-->|"watch unassigned Pods; bind to nodes"| API
        CCM["cloud-controller-manager (optional)"] <-->|"watch cloud-related objects; report status"| API
    end
    CCM <-->|"manage supported cloud resources"| Cloud["Cloud provider APIs"]
    subgraph Worker["Worker node (repeated across the cluster)"]
        KL["kubelet"] -->|"CRI: start and stop containers"| RT["Container runtime"]
        RT -->|"run containers"| Pod["Application Pods"]
        RT -->|"set up Pod networking"| CNI["CNI plugins"]
        KL -->|"mount volumes when requested"| CSI["CSI node plugin (if installed)"]
        DP["Service data plane: kube-proxy or alternative"] -->|"forward traffic"| Pod
    end
    KL <-->|"watch assigned Pods; report Pod and node status"| API
    DP <-->|"observe Services and EndpointSlices"| API
    DNS["CoreDNS (cluster add-on)"] <-->|"discover Kubernetes names"| API
    Client["Client Pod"] -->|"resolve Service name"| DNS
    Client -->|"connect to Service IP"| DP
```

### Components and their relationships

| Component | Role and main dependency |
|---|---|
| **API server** | Exposes the Kubernetes API. Authenticates and authorizes clients, runs admission for applicable requests, and persists object changes in etcd. Controllers, schedulers, and kubelets coordinate through this API. |
| **etcd** | Stores Kubernetes API state, including workload definitions and status. Application data on persistent volumes has a separate lifecycle and backup plan. |
| **Controller manager** | Runs controllers such as Deployment, ReplicaSet, Node, and EndpointSlice controllers. Each watches relevant objects and writes changes through the API to move the cluster toward the desired state. |
| **Scheduler** | Filters and scores nodes for unassigned Pods using inputs such as resource requests and placement constraints. It records the assignment through the API. |
| **Kubelet and container runtime** | The kubelet sees Pods assigned to its node, asks a runtime such as containerd to manage their containers through CRI, runs probes, and reports status. |
| **CNI and Service data plane** | CNI configures Pod networking. kube-proxy or a replacement programs the path from a Service address to its endpoints. A single networking implementation can provide both capabilities. |
| **CoreDNS** | Normally resolves Kubernetes Service and Pod DNS records inside the cluster. Clients use the DNS response to open the connection. |
| **CSI components** | Storage controllers and drivers can provision or attach a volume when requested. The CSI node plugin helps mount it on the node where the Pod runs. |
| **Cloud controller manager and ingress controllers** | These optional integrations reconcile infrastructure or routing resources. A cloud controller manager integrates with provider APIs, and an Ingress or Gateway controller configures a data plane that serves external traffic. |

### Two paths through the same cluster

1. **Deploy an application.** `kubectl apply` sends the Deployment to the API server. The Deployment controller creates a ReplicaSet, and the ReplicaSet creates Pods. The scheduler assigns each Pod to a node. The node's kubelet starts its containers and reports readiness. The EndpointSlice controller records matching Service endpoints and their readiness. These steps happen through separate reconciliation loops, so the apply can succeed while the application is still starting.
2. **Call the running application.** A client resolves `orders` through cluster DNS and connects to the Service IP. The Service data plane forwards the connection to an eligible endpoint. That endpoint can be on another worker. The API server distributes configuration and state to the components that program this path. It does not proxy ordinary Service traffic.

**Example.** If `kubectl` cannot reach the API server, already-programmed routes may continue serving existing Pods. New deployments and endpoint updates can stall. If the API is healthy and Pods are ready but Service requests fail, check DNS, EndpointSlices, and the node data plane. These symptoms point to different parts of the architecture.

[Kubernetes components](https://kubernetes.io/docs/concepts/overview/components/) · [Cluster architecture](https://kubernetes.io/docs/concepts/architecture/) · [Kubernetes Services](https://kubernetes.io/docs/concepts/services-networking/service/)

### Inside a Pod — network and volume mounts

This example pairs the orders application with a **telemetry sidecar** in the same Pod.
The Service sends requests to the orders application's port. The sidecar scrapes metrics
over `localhost`, reads application logs from a shared volume, and sends telemetry to a
collector. Each replica can run its own sidecar alongside its application container.

```mermaid
flowchart LR
    Client["Client Pod"] -->|"HTTP to Service port 80"| Svc["Service: orders"]
    subgraph Node["Worker node"]
        subgraph Pod["Orders Pod"]
            Net["Shared network namespace<br/>Pod IP, loopback, port space"]
            App["Application container<br/>HTTP listener on port 8080"]
            Sidecar["Sidecar container<br/>telemetry agent"]
            AppMount["Application mount: /work/logs"]
            SidecarMount["Sidecar mount: /data/logs"]
            Net -->|"deliver to port 8080"| App
            Sidecar -->|"scrape localhost:8080/actuator/prometheus"| Net
            App -->|"write app.log"| AppMount
            Sidecar -->|"read app.log"| SidecarMount
        end
        Volume["Same Pod volume: emptyDir"]
        AppMount --- Volume
        SidecarMount --- Volume
    end
    Svc -->|"forward to Pod IP on port 8080"| Net
    Sidecar -->|"export via Pod network"| Collector["Telemetry collector"]
```

- **Network.** Containers share the Pod's IP addresses and port space. The application
  listens on a Pod-reachable interface so Service traffic can reach it. Binding only to
  loopback would still allow the sidecar's `localhost` call, but the Service call would fail.
- **Filesystem.** Each container has its own root filesystem. A `volumeMount` maps the same
  Pod volume into each container. A log written at `/work/logs/app.log` is visible to
  the sidecar at `/data/logs/app.log`. The sidecar can mount it read-only.
- **Lifetime.** An `emptyDir` survives a container restart within that Pod. A replacement Pod
  gets a new empty volume. To retain data across Pod replacements, consider a PVC-backed
  volume and check its storage class, access mode, and retention behavior.
- **Lifecycle.** A native Kubernetes sidecar is declared under `initContainers` with
  container-level `restartPolicy: Always`. Once it has started, application startup can
  proceed while the sidecar keeps running. An ordinary init container runs to completion
  before application startup. This telemetry example assumes the application exposes the
  metrics endpoint and writes logs to the mounted directory.

[Kubernetes sidecar containers](https://kubernetes.io/docs/concepts/workloads/pods/sidecar-containers/) ·
[Pod networking](https://kubernetes.io/docs/concepts/workloads/pods/) ·
[Kubernetes volumes](https://kubernetes.io/docs/concepts/storage/volumes/) ·
[Storage and stateful workloads](#10-storage-and-stateful-workloads)

## 1. From a Deployment to a serving Pod

```mermaid
flowchart LR
    CI["CI applies Deployment"] --> API["API server records desired state"]
    API --> Deploy["Deployment controller"]
    Deploy --> Replica["ReplicaSet maintains Pod count"]
    Replica --> Pods["Unscheduled Pods"]
    Pods --> Scheduler["Scheduler assigns nodes"]
    Scheduler --> Kubelet["Kubelet starts containers and runs probes"]
    Kubelet --> Ready["Ready Pods"]
    Client["Internal client"] --> Service["Service DNS and port"]
    Service --> Ready
```

The API server handles Kubernetes API requests, etcd stores cluster state, and controllers continuously reconcile resources. The scheduler selects a node for an unscheduled Pod. On that node, the kubelet uses the container runtime to start containers and reports their health. A replacement Pod can have a new IP and land on a different node. Treat application state stored only in the container filesystem as disposable.

| Workload | When to choose it |
|---|---|
| Deployment | Interchangeable replicas of a stateless HTTP API or worker |
| StatefulSet | Stable per-replica identity or persistent volume claims for stateful workloads |
| DaemonSet | A node-local agent such as a log collector |
| Job | A task expected to finish, such as a controlled migration or backfill |
| CronJob | A Job created on a schedule. Design the task for retries and possible repeated execution. |

Run schema migrations as an explicit release step or a coordinated Job. During rolling updates, old and new app versions can serve simultaneously, so use backward-compatible database changes. [Kubernetes Deployments](https://kubernetes.io/docs/concepts/workloads/controllers/deployment/) · [Expand and contract migrations](../database-sql/solutions.md#7-destructive-database-migration-solution)

### Desired state is not an immediate result

| Field or mechanism | Meaning | Failure to avoid |
|---|---|---|
| `metadata.name`, namespace, UID | Name locates an object within its scope; UID identifies that particular lifetime | A replacement Pod with the same name is not the same Pod |
| `spec` | Desired configuration | A successful apply does not mean replicas are serving |
| `status` and conditions | Observed progress, availability, and failures | Reading only `replicas` in spec hides an unavailable Deployment |
| `generation` / `observedGeneration` | Desired-spec revision versus the revision a supporting controller has observed | Observation is not proof of application-level correctness |
| Labels and selectors | Group objects and connect controllers/Services to Pods | A mismatched selector can leave a healthy Pod unreachable |
| Owner references | Connect Deployment → ReplicaSet → Pod for lifecycle/garbage collection | Deleting a managed Pod is temporary; its controller normally replaces it |
| Finalizers | Delay removal until a controller completes cleanup | A terminating object can be waiting for cleanup, not ignoring deletion |

**Worked change:** changing the Deployment's Pod-template image creates a new ReplicaSet and a
rollout. Scaling replicas changes the desired count without requiring a new template revision.
Editing a live Pod is not the durable release workflow. Put intended changes in the owning
manifest. Controllers retry reconciliation, but cannot manufacture node capacity, fix a bad
image, or repair missing permissions.

### Pod phase, container state, and restart are different

A Pod's phase is `Pending`, `Running`, `Succeeded`, `Failed`, or `Unknown`. A container is
`Waiting`, `Running`, or `Terminated`. `CrashLoopBackOff` and `ImagePullBackOff` are useful
container waiting reasons shown by kubectl, not additional Pod phases. `Running` does not mean
`Ready`. Inspect conditions, container states, last termination details, events, and restart counts.

- Containers in one Pod share its network namespace/IP and can talk over localhost. They share
  files only through mounted volumes, not automatically through separate image filesystems.
- A container restart normally remains inside the same Pod on the same node. A replacement Pod
  is a new scheduling/lifecycle event. An `emptyDir` survives the former, not the latter.
- Regular init containers run to completion in order before application containers. An init
  container waiting forever for a dependency keeps the Pod from serving. Do not put a continuously
  running helper in an ordinary init container. Native sidecar lifecycle behavior depends on the
  cluster version and configuration; keep that distinct from a regular application container.
- Deployment Pods use `restartPolicy: Always`. Jobs use completion-oriented behavior with suitable
  restart/backoff/deadline settings. CronJob concurrency policy governs overlapping Jobs from that
  CronJob, not global exactly-once business execution. Make repeated work idempotent.

## 2. Route traffic and define health

A **ClusterIP Service** gives clients a stable in-cluster address and DNS name. Labels select Pods. EndpointSlices expose endpoint addresses and readiness, which the cluster's data plane uses for routing. In the example, clients reach `orders:80` in the same namespace, and the Service forwards traffic to the container's named `http` port on 8080. An Ingress controller or Gateway API implementation can add host and path routing. A `LoadBalancer` Service can request an external load balancer on a supported platform. [Kubernetes Services](https://kubernetes.io/docs/concepts/services-networking/service/)

| Probe | What failure means | Orders example |
|---|---|---|
| Startup | The container has failed to start within its probe budget and can be restarted. Liveness and readiness wait for startup success. | Allow roughly two minutes for JVM and Spring initialization. |
| Readiness | Mark the Pod unready and normally exclude it from Service traffic. | A process can be running while its application is still warming up. |
| Liveness | Restart the container after repeated failures. | Check the ability of the local process to recover. A shared database outage should rarely restart every API replica. |

Keep checks cheap and test them on the port that serves application traffic. Be deliberate about adding shared dependencies to readiness. If all replicas depend on the same failed database, withdrawing every endpoint changes how clients experience the outage. [Kubernetes probe behavior](https://kubernetes.io/docs/concepts/workloads/pods/probes/)

### Trace the complete request path

**Internal:** caller → cluster DNS → Service virtual IP → data-plane endpoint selection → Pod IP
and target port → application listener. CoreDNS resolves the name; it does not proxy each HTTP
request. CNI provides Pod networking; kube-proxy or an alternative data plane implements Service
forwarding. Implementation details vary between iptables, IPVS, and eBPF-based environments.

**External:** client → external load balancer / supported Gateway or Ingress controller → Service
or Pod endpoints, depending on implementation → application. An Ingress object without a
controller does not create a functioning proxy. Gateway API likewise requires installed resource
definitions and a compatible controller; it separates infrastructure and route responsibilities.
TLS termination, forwarded headers, timeouts, body limits, and retries must match the application.
A proxy retry of a non-idempotent POST can duplicate side effects.

#### External client to application Pod

This example uses a public load balancer in front of an in-cluster gateway proxy. The proxy
terminates TLS and routes `GET https://orders.example.com/orders/42` to the orders backend.
Here it sends traffic through the backend's ClusterIP Service.

```mermaid
flowchart LR
    Client["Browser or API client"]
    DNS["Public DNS"]
    LB["Public load balancer"]
    Client -.->|"1. Resolve orders.example.com"| DNS
    DNS -.->|"Return load balancer address"| Client
    Client -->|"2. HTTPS on port 443"| LB

    subgraph Cluster["Kubernetes cluster"]
        Proxy["Gateway or Ingress proxy"]
        Svc["orders ClusterIP Service<br/>port 80"]
        Pod["Ready orders Pod<br/>application on port 8080"]
        Route["Gateway API HTTPRoute or Ingress"]
        Controller["Gateway or Ingress controller"]
        Route -.->|"watched by"| Controller
        Controller -.->|"configures routing"| Proxy
        Proxy -->|"4. Match host and path; forward to backend"| Svc
        Svc -->|"5. Service data plane forwards to Pod IP:8080"| Pod
    end

    LB -->|"3. Forward connection to proxy"| Proxy
```

The dashed arrows show DNS lookup and routing configuration. The solid arrows carry the
request. The response returns to the client through the proxy and load balancer. Depending
on the implementation, the load balancer can implement the gateway itself, and the proxy can
route directly to Pod endpoints. [Kubernetes Ingress](https://kubernetes.io/docs/concepts/services-networking/ingress/)

| Mechanism | What it provides | What it does not provide |
|---|---|---|
| ClusterIP | Stable virtual IP and Service discovery inside the cluster | Public exposure or application authentication |
| NodePort | A Service port exposed on node addresses, subject to routing/firewall rules | Automatic TLS, public DNS, or universal reachability |
| LoadBalancer | Integration with a supported external/internal load balancer | Identical behavior, provisioning speed, or cost on every platform |
| Headless Service (`clusterIP: None`) | DNS discovery of endpoint addresses, useful for StatefulSets | The normal ClusterIP virtual-IP balancing path |
| Ingress / Gateway routes | Controller-managed HTTP host/path routing and other supported features | A replacement for NetworkPolicy, RBAC, or application authorization |

In the same namespace, `orders` resolves using DNS search paths. Across namespaces use
`orders.orders-lab` or the fully qualified Service name with your cluster's DNS suffix; do not
assume every cluster uses `cluster.local`. The Service's `port: 80` maps to `targetPort: http`,
which resolves to the named container port 8080. Declaring `containerPort` does not start a
listener or make Spring bind to the correct interface.

**Failure → diagnosis → fix:** Pod-IP:8080 works but Service:80 fails. Inspect Service selectors,
EndpointSlices, port names, readiness, and the data plane. If the short name fails but the
Service IP works, investigate DNS/search paths and DNS egress. If only external calls fail,
inspect routes/controller configuration and upstream health. A Service port-forward is useful
for application access but bypasses the normal Service routing path, so it is not a complete
network test.

## 3. Roll out and scale safely

With three replicas, `maxSurge: 1` allows one extra replica during a rollout, while `maxUnavailable: 0` tells the Deployment controller to preserve the desired availability during normal rollout progression. `minReadySeconds` requires continuous readiness before the new Pod counts as available. A bad image or a failing probe can stall a rollout. A progress deadline surfaces that failure. Use rollout status, events, and logs to decide whether to roll back or fix forward.

A PodDisruptionBudget controls eligible voluntary evictions, such as during a node drain. Deployment rollout settings control updates. Place replicas across suitable nodes or zones if the service must tolerate failures in those domains. Measure termination behavior end to end. Endpoint updates and request draining take time. Leave enough Pod termination grace for the Spring shutdown phases and any lifecycle hooks you add. [Deployment rollout mechanics](https://kubernetes.io/docs/concepts/workloads/controllers/deployment/) · [Pod disruptions](https://kubernetes.io/docs/concepts/workloads/pods/disruptions/)

Requests drive scheduling. CPU limits, if configured, can throttle workloads. A container that exceeds its memory limit can be killed. In this example, the 768 MiB memory limit covers JVM heap plus metaspace, thread stacks, direct buffers, and other native memory. Size from measurements and leave headroom. The sample omits a CPU limit so the service can burst when CPU is available. Cluster policy may require one. [Resource management](https://kubernetes.io/docs/concepts/configuration/manage-resources-containers/) · [JVM memory in containers](../docker/concepts.md#3-jvm-in-containers-cgroups-memory-ergonomics)

A HorizontalPodAutoscaler (HPA) changes workload replica count from metrics. For CPU utilization targets it needs a resource metrics API and relevant CPU requests. With three replicas at 80% average utilization against a 60% target, the baseline calculation is `ceil(3 × 80 / 60) = 4`, before limits, stabilization, and metric adjustments. Pod autoscaling and node autoscaling are separate. If additional Pods stay Pending, check resource requests and placement constraints. When enabling HPA, let it manage replicas instead of repeatedly applying a fixed replica count through GitOps. [Horizontal Pod Autoscaling](https://kubernetes.io/docs/concepts/workloads/autoscaling/horizontal-pod-autoscale/)

### Rollout safety is not automatic rollback

A Deployment exceeding its progress deadline reports failed progress; Kubernetes does not
therefore automatically restore the previous version. A delivery controller may implement that
policy. Use rollout history/status and application metrics to choose rollback or fix-forward.
A Deployment rollback restores an earlier Pod template, not database contents or the old contents
of a mutable ConfigMap. Preserve compatible database migrations and version configuration alongside
images. Readiness proves only what the readiness check actually tests.

### Termination and the 502/503 window

Endpoint withdrawal and local container shutdown progress asynchronously. A terminating endpoint
is normally marked not ready for regular traffic; this does not instantly drain every proxy cache
or already-established connection. The kubelet starts the grace-period clock, runs any `preStop`
hook, and asks the runtime to signal the container process. At the end of the grace period,
remaining processes can be forcibly killed. Ensure the entrypoint forwards signals to Java.

**Broken flow:** termination begins → application exits immediately → a proxy still sends traffic
or an in-flight request loses its connection → client sees an error.

**Correct design:** configure Spring graceful shutdown → budget for endpoint/proxy propagation,
hooks, and application draining → verify under concurrent traffic. A measured `preStop` delay
can help some topologies, but it consumes the **same** grace period and is not a universal fix.
The example's 45 seconds is an illustrative budget, not a guarantee: Spring's 25-second setting
is per shutdown phase, and additional phases/hooks may require more time. Long-lived requests,
WebSockets, queue consumers, and transactions need explicit drain/retry policies.

A PDB limits eligible voluntary disruptions; it does not prevent node/AZ failures or replace
rollout settings. With three healthy replicas and `minAvailable: 2`, one eligible eviction can
proceed. A second may wait for recovery. With only one replica and `minAvailable: 1`, drain can
block. Do not bypass the budget instead of diagnosing missing capacity or unhealthy replacements.

Reference: [Pod termination](https://kubernetes.io/docs/concepts/workloads/pods/pod-termination/)

## 4. Configuration, storage, and access

| Concern | Kubernetes mechanism | Check before production |
|---|---|---|
| Environment-specific settings | ConfigMap and application configuration | Environment variables are fixed for the life of a container. Mounted updates still need application reload behavior or a rollout. |
| Credentials | Secret, mounted file, or external secret integration | Base64 is an encoding. Enable appropriate encryption at rest and limit who can read secrets or create Pods that mount them. |
| API identity | ServiceAccount with scoped RBAC | Disable automatic token mounting when the application does not call the API. Use workload identity when the application needs a cloud API. |
| Pod traffic | NetworkPolicy | Policies require an enforcing CNI implementation. Test intended client, dependency, and DNS traffic. |
| Durable data | PersistentVolumeClaim and StorageClass, or a managed database | Check failure domain, access mode, reclaim policy, backup, and restore. A PVC alone does not supply application-level recovery. |

The example runs as a non-root UID, disallows privilege escalation, and drops Linux capabilities. The image must allow that UID to read and execute the app and write to any required directories. [Kubernetes security checklist](https://kubernetes.io/docs/concepts/security/security-checklist/) · [AWS workload identity context](../aws/concepts.md#iam-roles-for-service-accounts-irsa-on-amazon-eks)

## 5. Worked example — Deploy and inspect an orders service

Use a sandbox namespace with a reachable Spring Boot image that listens on 8080, includes Actuator, and exposes its liveness and readiness probe endpoints to the kubelet. Replace the example registry and image tag with your image before applying. Use an immutable digest for a repeatable release. The manifest keeps the Service internal and leaves database credentials and public routing to the deployment environment.

```yaml
--8<-- "modules/24-docker/examples/kubernetes/orders.yaml"
```

1. Set your sandbox context and create `orders-lab` with `kubectl create namespace orders-lab`. Apply the edited manifest with `kubectl -n orders-lab apply -f modules/24-docker/examples/kubernetes/orders.yaml`.
2. Run `kubectl -n orders-lab rollout status deployment/orders`. Expect three available replicas once all three Pods pass readiness and stay ready for the minimum interval.
3. Run `kubectl -n orders-lab get endpointslice -l kubernetes.io/service-name=orders`. Inspect the addresses and ready conditions with `-o yaml`. A port-forward can check app reachability, while an in-cluster caller to `http://orders/actuator/health/readiness` exercises normal Service routing.
4. In the sandbox, change the Deployment's readiness path to a URL that returns 404 and apply the change. Expect the new Pod to run but remain unready. With sufficient capacity and healthy old replicas, the Service continues routing to the old version.
5. Restore the earlier manifest with `kubectl -n orders-lab apply -f` using the corrected file, or use `kubectl -n orders-lab rollout undo deployment/orders` if the previous revision is the healthy one. Check rollout status and EndpointSlices again. Remove resources when the lab is finished.

### Diagnose from the first failing boundary

| Symptom | First checks |
|---|---|
| Pod stays Pending | `kubectl describe pod` for scheduling events. Check requests, node selectors, taints, quotas, and volume binding. |
| ImagePullBackOff | Check the image reference, registry access, pull credentials, and network reachability. |
| CrashLoopBackOff | Inspect `kubectl logs POD --previous` and the last termination reason. Check for application startup errors, liveness restarts, or OOM kills. |
| Running but unready | Compare the configured probe path and port with the app listener. Inspect probe failures and Spring startup logs. |
| Service resolves but requests fail | Check Service selectors, EndpointSlice readiness, target port, and NetworkPolicy before investigating external routing. |
| Rollout appeared healthy but errors rose | Compare release and error timing, confirm routing and probe coverage, and check termination timing and downstream connection pressure. |

??? question "A release has three old ready Pods and one new unready Pod. Why does it stall?"
    A rollout with one allowed surge Pod and zero allowed unavailable replicas cannot replace the old Pods until the new Pod becomes available. Inspect the new Pod's events and readiness check before increasing replica count or changing the rollout strategy.

??? question "Traffic spikes and HPA adds Pods, but request latency rises. What else should you check?"
    Look for pending replicas, CPU throttling, and application warm-up. Then check whether every new replica opens another database pool or increases downstream concurrency. Scaling the front end can expose the next bottleneck.

## 6. Scheduling and failure domains

The scheduler fits Pods using requests and placement constraints, not just current node CPU
usage. A cluster can look idle but have no node satisfying a large memory request, volume zone,
or required affinity. ResourceQuota can reject creation before scheduling; LimitRange can
supply defaults or reject invalid resource settings. Check namespace admission events too.

| Tool | Meaning | Failure/trade-off |
|---|---|---|
| `nodeSelector` | Require nodes with matching labels | No matching node leaves the Pod Pending |
| Required node/pod affinity | Hard placement relationship | Strict separation can prevent surge Pods during rollout |
| Preferred affinity | Scoring preference among feasible nodes | A preference is not a resilience guarantee |
| Taint and toleration | A taint repels Pods; a matching toleration permits consideration | Toleration does not reserve or select the node; pair with selection if required |
| Topology spread | Distribute selected Pods across labeled domains such as host/zone | `DoNotSchedule` protects a hard constraint but can block scheduling; `ScheduleAnyway` is soft |
| Node autoscaling | Add/remove eligible capacity according to the chosen implementation | Cannot fix an invalid selector, unavailable instance type, or impossible volume topology |

**Worked failure:** three replicas are ready on three nodes. Required one-Pod-per-node
anti-affinity plus `maxSurge: 1` needs a fourth eligible node for a surge Pod. If none exists,
the rollout can stall despite healthy application code. Choose additional capacity, a softer
placement policy, or an availability trade-off deliberately. Merely reducing CPU requests does
not solve a hard anti-affinity conflict.

For zone resilience, verify actual replica placement, capacity in surviving zones, and dependency
availability. Three replicas on one node do not tolerate that node's loss. A zone label in a
manifest alone is not proof of multi-zone availability.

## 7. Resource management and JVM failures

| Setting or symptom | Meaning | Backend consequence |
|---|---|---|
| CPU request `250m` | Quarter-core scheduling request and a basis for CPU sharing under contention | Not a hard ceiling and not guaranteed unused capacity at all times |
| CPU limit | Kernel CPU bandwidth constraint when configured | Throttling can increase startup/GC/request latency even without a restart |
| Memory request | Scheduling and eviction-related input | Not a private preallocated heap or a hard maximum |
| Memory limit | Container memory boundary | Crossing it can cause an OOM kill, without a Java heap exception |
| Ephemeral-storage pressure | Writable layers, logs, and disk-backed temporary volumes consume local storage | A node may evict Pods even if Java heap is healthy |
| QoS class | Guaranteed, Burstable, or BestEffort according to resource configuration | Affects eviction behavior, not immunity to failure |

The baseline is **Burstable**, not Guaranteed. For the conventional container-resource model,
Guaranteed requires matching CPU and memory requests/limits for every container. Omitting a CPU
limit trades predictable per-container caps for burst access; namespace policy may override it.
Node pressure eviction, a container OOM kill, and the JVM throwing `OutOfMemoryError` are different
failure paths. Inspect the actual termination reason and events before tuning.

**Illustrative memory budget:** within 768 MiB, a 384 MiB heap leaves 384 MiB for metaspace,
code cache, stacks, direct/native allocations, and headroom. That is arithmetic, not a tested
sizing recommendation. Thousands of threads or large direct buffers can exhaust the remainder.
Measure container working set/RSS, heap occupancy, thread counts, direct buffers, and GC behavior.
Container-aware heap percentages do not cap all JVM/native memory. See the canonical
[JVM container explanation](../docker/concepts.md#3-jvm-in-containers-cgroups-memory-ergonomics).

**Failure → fix:** a process is OOMKilled with low heap usage. Inspect native/direct memory,
thread counts, memory-backed volumes, and the effective container limit rather than only raising
`-Xmx`. For CPU latency, compare throttling metrics, node contention, and GC/application work.
`kubectl top` provides useful current usage when the metrics API exists, but not historical
throttling or proof of the original peak.

## 8. Configuration, secrets, and runtime hardening

### Load external Spring configuration

This ConfigMap contains non-secret settings only:

```yaml
--8<-- "modules/24-docker/examples/kubernetes/orders-config.yaml"
```

The following is a **strategic-merge Deployment patch**, not a standalone resource. It mounts
the whole ConfigMap directory, adds Spring's configuration location, makes the root filesystem
read-only, supplies bounded disk-backed `/tmp`, and adds a soft host-spread preference:

```yaml
--8<-- "modules/24-docker/examples/kubernetes/orders-runtime.patch.yaml"
```

After the baseline Deployment exists in your sandbox, first run
`kubectl -n orders-lab apply -f modules/24-docker/examples/kubernetes/orders-config.yaml`, then
`kubectl -n orders-lab patch deployment orders --type=strategic --patch-file modules/24-docker/examples/kubernetes/orders-runtime.patch.yaml`. The patch merges the named container and keeps existing probes/resources.
It is separate from the baseline so you can inspect each change. Adapt writable paths and volume
ownership to your actual image; read-only-root does not make an incompatible image work.

| Delivery method | What an update does | Required application/release behavior |
|---|---|---|
| ConfigMap/Secret via environment | Existing container keeps the old environment | Replace containers through a controlled rollout |
| Whole projected volume | Files are eventually refreshed, not instantly | Application must reopen/reload files; Spring does not generally rebind all beans automatically |
| `subPath` volume mount | Does not receive the normal projected-volume updates | Replace Pods or use a supported different design |
| Versioned immutable config | New configuration gets a new identity | Update the Pod template reference, keeping rollback-compatible versions |

The baseline's explicit environment settings take precedence over the same file properties.
To change them, update the owning environment configuration too. A ConfigMap content update
alone does not change the Deployment Pod template or automatically trigger its rollout. A
controlled restart or a version/checksum-driven template change can do so. Avoid claiming that
a mutable file update is an application-level transaction.

### Secrets and write paths

Use a Secret or an approved external secret/CSI integration for credentials, not a ConfigMap.
Do not commit real values to this repository. Base64 is not encryption; secure API access,
encryption at rest, backup handling, and audit access. Pod creation privileges can indirectly
expose mounted secrets, so restricting only `get secrets` is insufficient.

Mounted credential rotation must coordinate with application reload and connection pools.
An external provider refreshing a file does not automatically rebuild a DataSource. Prefer
short-lived workload identity for cloud APIs where supported. Never place secret values in
logs, command examples, or diagnostic dumps shared without review.

Disk-backed `emptyDir` consumes node ephemeral storage; `sizeLimit` is not a reservation.
Memory-backed `emptyDir` uses memory accounting instead. Read-only root filesystems still need
explicit writable paths such as `/tmp`; container logs should normally go to stdout/stderr,
with collection and retention handled separately.

## 9. Security, identity, and network isolation

### Distinguish the authorization layers

| Mechanism | Governs | Does not govern |
|---|---|---|
| ServiceAccount | Workload identity for Kubernetes API authentication | Application user login |
| Role + RoleBinding | Namespaced API permissions; a RoleBinding can also reference a ClusterRole within that namespace | Packet flow or cloud IAM permissions |
| ClusterRole + ClusterRoleBinding | Reusable API rules and cluster-wide binding | Fine-grained application business authorization |
| Pod Security Admission | Enforces selected Pod Security Standards at admission | Network isolation or proof an image is trustworthy |
| Container security context | UID, capabilities, privilege escalation, filesystem and seccomp settings | Which customer records an authenticated user may read |
| Workload identity | Federation from workload identity to cloud authorization | Permission to call every Kubernetes API |

For an app that never calls the Kubernetes API, keep automatic token mounting disabled as in
the baseline. If access is needed, grant only necessary verbs/resources; avoid wildcards and
`cluster-admin`. Secret `list`/`watch` can disclose data too. Namespaces scope many resources,
but are not a complete hostile-tenant isolation boundary. Apply RBAC, network restrictions,
resource quotas, admission policies, and appropriate node/workload isolation.

An authorized operator can inspect permissions with
`kubectl auth can-i get secrets --as=system:serviceaccount:orders-lab:default -n orders-lab`.
Impersonation itself requires permission; a denied impersonation is not evidence of the target
identity's permissions. Audit the actual application ServiceAccount and granted bindings.

### NetworkPolicy is additive and direction-specific

This optional policy selects **only orders Pods**. It isolates their ingress and egress,
allows same-namespace `orders-client` Pods on 8080, DNS to conventional CoreDNS-labeled Pods,
and PostgreSQL to same-namespace `orders-db` Pods on 5432:

```yaml
--8<-- "modules/24-docker/examples/kubernetes/orders-network-policy.yaml"
```

Apply only to the sandbox after adapting DNS and dependency selectors. It does not create a
client, database, or DNS server. The ordinary baseline has no database requirement; the database
rule illustrates an optional dependency. Real RDS/managed endpoints need a platform-appropriate
egress design, not a selector for nonexistent Pods. CoreDNS labels and node-local DNS routing
vary; the DNS rule must match your cluster. Monitoring callers, ingress controllers, and other
external dependencies also need deliberate allowances.

- Policies require a CNI/data plane that enforces them. An accepted API object alone proves nothing.
- Once selected for a direction, a Pod is isolated in that direction; allowed traffic is the
  union of matching policies. There is no ordered firewall-style "last deny wins".
- For Pod-to-Pod traffic, source egress **and** destination ingress must permit the connection
  if each side is isolated. Reply traffic for allowed connections is implicitly allowed.
- A peer with namespace and Pod selectors in the **same item** means both must match. Separate
  peer items are alternatives. A Pod-only peer normally selects within the policy namespace.
- Standard NetworkPolicy is primarily L3/L4, not HTTP-path or authenticated-user authorization.
  Service address translation and node traffic have implementation-specific considerations.

**Failure → fix:** after isolation, DNS stops working. Check TCP/UDP 53, actual DNS addresses,
namespace/Pod labels, and node-local DNS behavior. Do not remove all isolation just because the
first allow rule was wrong. Test allowed and denied traffic from real in-cluster callers;
port-forward success is not proof of NetworkPolicy correctness.

Reference: [NetworkPolicy semantics](https://kubernetes.io/docs/concepts/services-networking/network-policies/)

### Worked example — Gateway ingress and sidecar egress

The public load balancer and Gateway or Ingress configuration control the HTTPS listener,
TLS, and HTTP routes. Inside the cluster, use NetworkPolicy to constrain the backend
connection to the selected orders Pods. This example assumes a dedicated in-cluster gateway
proxy with ordinary Pod networking.

| Connection | Source egress | Destination ingress |
|---|---|---|
| Gateway → orders | Gateway Pods in `edge-lab` can reach orders Pods in `orders-lab` on TCP 8080. | Orders Pods allow gateway Pods in `edge-lab` on TCP 8080. |
| Orders sidecar → telemetry collector | Orders Pods can reach collector Pods in `telemetry-lab` on TCP 4317, the example's OTLP/gRPC port. | If collector ingress is isolated, also allow orders Pods from `orders-lab` on TCP 4317 in the collector's policy. |
| Sidecar → app over `localhost:8080` | Both containers share the same Pod network namespace. | Standard NetworkPolicy cannot filter their loopback calls or grant collector access to the sidecar alone. |

The following policies supplement the [orders isolation example](#networkpolicy-is-additive-and-direction-specific).
Apply the baseline in `orders-lab` so the orders Pods retain their DNS and optional
PostgreSQL rules. Other matching policies can also permit traffic because the allow rules
are additive.

```yaml
--8<-- "modules/24-docker/examples/kubernetes/orders-gateway-telemetry-policy.yaml"
```

This lab assumes the namespaces, labeled Pods, proxy routes, and collector already exist.
Match policies to the actual proxy and collector labels, and check DNS, backend Service
translation, and port handling with your cluster's network plugin. The orders Service listens
on port 80, while this policy describes the destination Pod port 8080. Use these narrow rules
with a dedicated lab gateway. A shared gateway can require other backend, DNS, or control-plane
connections, especially if the proxy also hosts its controller.

In the sandbox, verify a request through the gateway and confirm it reaches orders on 8080.
Try the same backend connection from a Pod with an unrelated label in `edge-lab` and expect
it to fail unless another policy allows it. Verify that telemetry reaches the collector
and that the orders Pods can still resolve DNS and reach their configured dependencies.
[NetworkPolicy semantics and limitations](https://kubernetes.io/docs/concepts/services-networking/network-policies/)

## 10. Storage and stateful workloads

**Provisioning flow:** a Pod references a PersistentVolumeClaim (PVC) → the claim requests
capacity/access characteristics and a StorageClass → a compatible PersistentVolume (PV) is
bound or provisioned by the storage integration → the CSI driver attaches/mounts as appropriate.
A StorageClass using `WaitForFirstConsumer` can defer binding until placement topology is known.
A Pending claim may therefore be expected until a suitable consumer can be scheduled.

| Choice | Meaning | Important limitation |
|---|---|---|
| Container writable layer | Per-container writable filesystem | Lost on replacement; not database durability |
| `emptyDir` | Scratch volume tied to a Pod lifetime | Survives a container restart, not Pod deletion/replacement |
| `ReadWriteOnce` | Read/write attachment by one node | Can allow multiple Pods on that node; not "one Pod only" |
| `ReadWriteOncePod` | Single-Pod read/write access with supported CSI setup | Verify driver and cluster prerequisites |
| `ReadWriteMany` | Multi-node read/write access where supported | Does not coordinate concurrent database writers for you |
| PV reclaim policy | `Retain` or `Delete` behavior after claim release | Deleting a claim may ultimately delete backing storage; verify before cleanup |

A StatefulSet gives stable ordinal identity and can give each replica a PVC through
`volumeClaimTemplates`, commonly with a headless Service for discovery. It does not configure
database replication, leader election, backups, or corruption recovery. Storage can also pin
placement to a zone; replacement on another node may wait for detach/attach, and another zone
may not be feasible. Prefer a managed database when that reduces operational risk appropriately.

**Failure → diagnosis → fix:** a replacement database Pod is Pending or stuck mounting. Check
PVC/PV status, StorageClass, scheduler/CSI events, zone constraints, access mode, and attachment
state. Do not delete the PVC to "unstick" it. Follow a storage-specific recovery procedure.
Snapshots and backups need application-consistency and restore testing; a PVC is not a backup.

Reference: [Persistent volumes and access modes](https://kubernetes.io/docs/concepts/storage/persistent-volumes/)

## 11. Autoscaling and delivery ownership

### Optional HPA and disruption budget

```yaml
--8<-- "modules/24-docker/examples/kubernetes/orders-scaling.yaml"
```

The CPU HPA needs the resource metrics API and CPU requests. Apply this file only after the
baseline exists. It keeps 3–6 replicas and a five-minute scale-down stabilization window; actual
scaling also depends on controller behavior, metric availability, and other constraints. Missing
metrics and not-yet-ready Pods affect decisions. A CPU request is the denominator of utilization:
changing requests changes the meaning of a 60% target even if CPU usage stays the same.

| Scaling signal | Useful when | Risk |
|---|---|---|
| CPU utilization | CPU demand tracks throughput reasonably | I/O-bound workers may have long queues with low CPU |
| Custom/external queue metrics | Backlog or age represents unmet work | Needs a supported metrics adapter and meaningful per-replica capacity model |
| Node capacity signal | New Pods cannot fit on available nodes | New nodes take time; hard constraints and cloud quotas can still block them |

**Connection-budget example:** six replicas × Hikari maximum pool size 20 = up to 120 database
connections, before migration jobs, other apps, and rollout overlap. Surge and terminating Pods
can increase concurrent processes further. Do not set HPA maximum from CPU alone. Bound database
pools and downstream concurrency, observe queueing, and leave operational headroom. Virtual
threads do not increase database capacity.

When HPA owns the replica field, configure your delivery tool's field ownership/diff behavior
so it does not continually restore `replicas: 3`. The baseline deliberately includes that field
for the non-HPA lesson; adapt the maintained source when enabling HPA, rather than blindly
reapplying it unchanged. Removing a field from an existing managed object also deserves a
controlled transition, not an assumption about apply ownership.

### Helm, Kustomize, and GitOps

See [Kubernetes and Helm templates](templates.md) for examples of what each template creates and when to use it.

- **Helm** packages and templates related resources, with release/value conventions. Inspect
  rendered output; a valid template can still produce an unsafe Service selector or broad grant.
- **Kustomize** composes resources and overlays/patches without a general templating language.
  The example directory also contains a Kustomization combining the baseline, ConfigMap, and
  runtime patch. Preview it without contacting a cluster using
  `kubectl kustomize modules/24-docker/examples/kubernetes`. It sets namespace `orders-lab` but
  does not create that namespace. It deliberately excludes optional HPA/PDB and NetworkPolicy;
  those need separate prerequisite checks. The patch command in section 8 is an alternative
  way to explore the same change, not an additional required step after applying the composition.
- **GitOps controllers** reconcile a repository's desired state. Emergency manual changes may
  be reverted. Commit durable fixes through the owning workflow and understand which fields
  other controllers own.
- Use immutable image digests for repeatable deployment, scan/sign according to policy, and
  version configuration and migration compatibility. Mutable tags can produce different code
  under an apparently unchanged release identifier.

The local composition is source-backed too:

```yaml
--8<-- "modules/24-docker/examples/kubernetes/kustomization.yaml"
```

## 12. Troubleshoot by boundary, not by restarting everything

Start with context, namespace, release timing, and impact. Read evidence before changing state.
The commands below are diagnostic examples, not a reason to collect or share secret contents.

| Boundary | Commands/evidence | Next distinction |
|---|---|---|
| Desired → admitted | `kubectl -n orders-lab get deployment orders -o yaml`, `get events --sort-by=.metadata.creationTimestamp` | Is creation rejected by quota, policy, or missing references? |
| Admitted → scheduled | `kubectl -n orders-lab describe pod POD` | Capacity versus hard placement versus volume topology |
| Scheduled → started | Container states/events and `kubectl -n orders-lab logs POD -c orders --previous` | Pull failure, bad entrypoint, application failure, OOM kill, or probe restart |
| Started → ready | Probe configuration, application logs, Pod conditions | Wrong path/port, dependency policy, slow warm-up, or genuine unhealthy app |
| Ready → reachable | `get service orders -o yaml`, `get endpointslice -l kubernetes.io/service-name=orders -o yaml` | Selector/port/readiness versus DNS, policy, or data plane |
| Reachable → fast/correct | Request rates/errors/latency, JVM/GC, throttling, DB pools, trace spans | Application bottleneck, dependency saturation, retry amplification, or shutdown errors |

`kubectl top pods -n orders-lab` needs a working metrics API. Cluster events are transient;
centralize logs and retain metrics/traces for incidents. Correlate release revision, Pod/container,
node, namespace, request/trace ID, and dependency behavior. Avoid logging credentials or request
PII. A successful HTTP probe is not an SLO or a correctness check.

If the image lacks a shell or diagnostic tools, use an approved ephemeral debug container and
appropriate permissions rather than modifying the production image during an incident. Network
namespace access and process inspection are separate capabilities; Pod security and runtime
support affect what debugging can do.

### Worked incident — every rollout causes brief gateway errors

1. **Symptoms:** errors align with old Pod termination, while new Pods become ready normally.
2. **Evidence:** compare gateway upstream failures, EndpointSlice changes, request durations,
   application shutdown logs, and container exit details. Check whether PID 1 forwards signals.
3. **Hypotheses:** readiness targets the wrong port, draining is too short, a hook consumes the
   grace period, or a gateway's endpoint updates lag behind process shutdown.
4. **Fix according to evidence:** correct probe coverage, enable graceful shutdown, adjust measured
   draining/grace budgets and proxy timeouts, and keep in-flight operations retry-safe.
5. **Verification:** under sandbox traffic, roll out a compatible version and account for accepted,
   completed, failed, and retried requests. A green rollout status alone does not prove zero errors.

### Worked incident — HPA adds replicas and PostgreSQL saturates

New replicas start their own connection pools. Database connections and lock waits rise while
front-end CPU falls. Check active/idle/pending pool metrics, database limits/query waits, rollout
overlap, and downstream retry counts. Cap aggregate connection demand, tune slow transactions,
and scale only within the dependency budget. More replicas can otherwise amplify the incident.

## 13. Sandbox exercises and senior self-checks

The baseline requires your own reachable image, Actuator endpoints, sufficient capacity, and
cluster permissions. Optional examples have additional prerequisites. Apply them one at a time;
there is intentionally no command that blindly applies every file, including the patch.

| Exercise | Action in the sandbox | Expected acceptance evidence |
|---|---|---|
| Readiness failure | Use the section 5 bad-path experiment, then restore the valid manifest | New Pod unready, old healthy endpoints retained when capacity permits, rollout resumes after correction |
| Configuration + hardening | Apply the ConfigMap then runtime patch from section 8 | Application starts as non-root with read-only root and writable `/tmp`; inspect effective non-secret configuration |
| Configuration refresh | Change only the ConfigMap logging property and observe files versus app behavior, then perform a controlled rollout | File projection and application property reload are distinguished; replacement uses the intended configuration |
| Placement | Inspect Pod nodes after the soft spread patch; compare against available topology | Record actual distribution; explain why a one-node cluster cannot demonstrate node-failure resilience |
| Network isolation | Apply the adapted policy; call from approved `orders-client` and unapproved Pods using approved diagnostic images | Allowed call succeeds, unapproved call fails, DNS and intended dependency access still work; requires enforcing CNI |
| HPA | With metrics and bounded synthetic load, apply scaling resources and watch desired/current/ready replicas | Explain scaling from metrics, record downstream demand, and verify scale-down behavior rather than assuming instant change |
| Graceful shutdown | Roll out a compatible change under traffic, including a bounded slow request | Track successful completions, failures, and retries; verify actual drain fits termination budgets |

Cleanup is a separate, potentially destructive action. Inventory only the sandbox resources you
created; check PVC reclaim policies and cloud resources before removal. Do not delete a shared
namespace or PVC as a shortcut. These exercises do not claim cluster execution by this repository.

??? question "A Pod is Running but users get connection failures. What has Running not proved?"
    It has not proved readiness, a correct Service selector/target port, DNS, policy, gateway
    routing, or an application listening on the intended interface. Inspect each boundary from
    the Pod outward rather than restarting it first.

??? question "Why can a 768 MiB container be OOMKilled with only a 300 MiB used heap?"
    Heap is only part of memory. Native allocations, direct buffers, metaspace, stacks, and
    memory-backed files can exceed the remaining budget. Confirm container termination evidence
    and distinguish this from node-pressure eviction or a Java heap OutOfMemoryError.

??? question "Does minAvailable: 2 guarantee two replicas survive an AZ loss?"
    No. A PDB controls eligible voluntary evictions, not involuntary AZ loss. Placement,
    surviving capacity, dependency resilience, and recovery behavior determine the actual result.

??? question "Why did rollback not restore yesterday's configuration?"
    A Deployment rollback restores the Pod template, not mutable ConfigMap contents or database
    state. Use versioned configuration and backward-compatible migrations, and verify the exact
    image/configuration pair being restored.

??? question "Does a matching toleration make the scheduler choose a tainted node?"
    No. It permits scheduling despite the matching taint. Selection still depends on feasibility
    and scoring; use appropriate node selection/affinity if that node class is required.

??? question "Does an accepted NetworkPolicy prove the application is isolated?"
    No. The data plane must enforce it, selectors must match, and other additive policies may
    allow more traffic. Test both permitted and denied routes, including DNS and dependencies.

## Related

- [Docker, JVM sizing, and shutdown](../docker/concepts.md)
- [AWS architecture and EKS](../aws/concepts.md)
- [Spring Boot Actuator and production readiness](../spring-boot/concepts.md)
