# Kubernetes resource kinds

A manifest's **`kind`** names the object you want Kubernetes to manage. **`apiVersion`**
selects the API group and version for that object. For example, a Deployment uses
`apps/v1`, a Service uses `v1`, and a CronJob uses `batch/v1`. **`metadata`** names the
object and supplies labels or annotations. Most objects use **`spec`** for desired state,
and controllers report observed state in **`status`**. Some kinds have other fields,
such as `data` on a ConfigMap.

Most application objects live in a namespace. Nodes, PersistentVolumes, StorageClasses,
ClusterRoles, and CRDs are examples of cluster-scoped resources. A cluster's available
kinds depend on its API version, feature gates, and installed extensions. Use
`kubectl api-resources` against your cluster, then inspect fields with
`kubectl explain deployment.spec.template --api-version=apps/v1` or
`kubectl explain service.spec --api-version=v1`.
[Kubernetes API reference](https://kubernetes.io/docs/reference/kubernetes-api/)

## Workloads — choose who creates and replaces Pods

```mermaid
flowchart LR
    D["Deployment"] -->|"creates and manages"| RS["ReplicaSet"]
    RS -->|"creates interchangeable replicas"| P1["API Pods"]
    C["CronJob"] -->|"creates on schedule"| J["Job"]
    J -->|"creates Pods that run to completion"| P2["Batch Pods"]
    ST["StatefulSet"] -->|"creates replicas with stable identities"| P3["Stateful Pods"]
    DS["DaemonSet"] -->|"creates one per eligible node"| P4["Node-agent Pods"]
```

Follow the arrows backward when debugging a Pod. For example, check the Job for retry and
completion settings, then the CronJob for schedule and concurrency settings.

| Kind | Why and when to use it | How to configure it |
|---|---|---|
| **Pod** | Run one or more tightly coupled containers as a unit. Direct Pods are useful for short diagnostics. | Declare `spec.containers`, volumes, and probes as needed. A bare Pod has no workload controller to replace it if it disappears. |
| **Deployment** | Run interchangeable replicas of an API or worker and roll out updates. | Set `replicas`, selectors, and `spec.template`. The selector must match the template labels. The controller owns ReplicaSets and rolls out changes to the Pod template. |
| **ReplicaSet** | Maintain a target number of Pods. Usually inspect it when diagnosing a Deployment. | Check owner references and replica status. Use a Deployment when you also need rollout and revision management. |
| **StatefulSet** | Give replicas stable identities and, when needed, stable individual storage. Use it for workloads that depend on identity, ordering, or storage ownership. | Set `serviceName`, usually naming a headless Service, matching selectors, and a Pod template. Add `volumeClaimTemplates` for per-replica claims. Configure replication and backups separately. |
| **DaemonSet** | Run a node-local agent on each eligible node, such as a log collector. | Set a matching selector and Pod template. Use node selectors, affinity, and tolerations to define eligible nodes. |
| **Job** | Run work that should finish, such as a one-off export or migration. | Use a Pod template with `restartPolicy: Never` or `OnFailure`. Set retry and time limits with `backoffLimit` and `activeDeadlineSeconds`. Design for repeat execution. |
| **CronJob** | Create Jobs on a schedule, such as nightly reconciliation. | Set `schedule`, `timeZone`, and `jobTemplate`. Choose a `concurrencyPolicy` and consider missed runs, history limits, and idempotency. |

**Choose by lifecycle.** The orders HTTP API runs continuously, so use a Deployment.
A nightly reconciliation creates a Job on schedule, so use a CronJob. A one-time
reconciliation can run as a Job with the same image. A ledger that needs individual
replica identities and claims may use a StatefulSet. A telemetry **sidecar** is a
container inside the Pod spec. Use a DaemonSet when you want an agent per node instead.

[Workload controllers](https://kubernetes.io/docs/concepts/workloads/controllers/) ·
[Job example](/topics/kubernetes/templates.md#volume-claim-templates-decide-who-owns-the-data) ·
[CronJob and StatefulSet manifests](templates.md)

## Networking — choose discovery, routing, or isolation

```mermaid
flowchart LR
    GC["GatewayClass"] -.->|"identifies implementation for"| G["Gateway"]
    R["HTTPRoute"] -.->|"attaches to"| G
    R -.->|"references backend"| S["Service"]
    C["External client"] -->|"HTTPS"| DP["Gateway data plane"]
    G -.->|"configures listener via controller"| DP
    DP -->|"forwards to backend"| S
    S -->|"forwards to eligible Pod"| P["Ready Pod"]
    S -.->|"associated endpoint records"| E["EndpointSlice"]
    E -.->|"records address and readiness"| P
    NP["NetworkPolicy"] -.->|"selects Pods and constrains connections"| P
```

Solid arrows show one request path. Dashed arrows show API references, backend state, and
policy. Some gateway implementations forward straight to Pod endpoints. An Ingress resource
can define the HTTP route in a different API.

| Kind | Why and when to use it | How to configure it |
|---|---|---|
| **Service** | Give clients a stable endpoint for a changing backend. | Match Pod labels with `spec.selector`; map the client-facing `ports[].port` to `targetPort`. Choose the exposure model below. |
| **EndpointSlice** | Represent backend addresses, ports, and conditions for a Service. Usually inspect it when traffic fails. | The EndpointSlice controller normally manages slices for selector-based Services. A selectorless Service can use explicitly managed slices linked by the Service-name label. |
| **Ingress** | Route external HTTP(S) by host and path through an installed controller. | Set an `ingressClassName`, TLS and routing rules as needed, and the backend Service and port. Check the controller and external load balancer. |
| **IngressClass** | Tell Ingress resources which controller implementation should handle them. | Define the controller identifier and reference the class from the Ingress. Usually platform-managed. |
| **GatewayClass, Gateway, HTTPRoute** | Use Gateway API to separate gateway infrastructure, listeners, and application routing. | Install compatible Gateway API CRDs and a controller. The Gateway references a class, and the HTTPRoute attaches to the Gateway and names its backend. Check listener attachment and cross-namespace permissions. |
| **NetworkPolicy** | Constrain inbound or outbound Pod connections. | Select Pods and allow the required peers and ports. Use a network plugin that enforces it. Check both ends when both are isolated. |
| **ServiceAccount** | Give Pods a workload identity for API calls and integrations. | Set `serviceAccountName` on the Pod and bind only the necessary permissions. API identity and network access are separate controls. |

These are **Service types and configurations**, all under `kind: Service`:

| Service choice | When to use it |
|---|---|
| `ClusterIP` | Default. Reach the backend using an internal virtual IP and DNS. |
| `NodePort` | Expose a port on cluster nodes where your routing and firewall design needs it. |
| `LoadBalancer` | Request an external or internal load balancer from a supported implementation. |
| `ExternalName` | Return a DNS alias for another hostname. The Service creates no proxy. |
| Headless (`clusterIP: None`) | Discover individual endpoints, commonly for StatefulSet peers. Headless is a configuration rather than a separate Service type. |

[Services](https://kubernetes.io/docs/concepts/services-networking/service/) ·
[Ingress](https://kubernetes.io/docs/concepts/services-networking/ingress/) ·
[Gateway API](https://gateway-api.sigs.k8s.io/api-types/gateway/) ·
[Orders network policy example](concepts.md#worked-example-gateway-ingress-and-sidecar-egress)

## Configuration, credentials, and access

```mermaid
flowchart LR
    P["Pod"] -->|"reads settings from"| C["ConfigMap"]
    P -->|"consumes credentials from"| S["Secret"]
    P -->|"runs as"| SA["ServiceAccount"]
    RB["RoleBinding"] -->|"names subject"| SA
    RB -->|"references rules"| R["Role or ClusterRole"]
    CRB["ClusterRoleBinding"] -->|"names subject"| SA
    CRB -->|"references cluster-wide grant"| CR["ClusterRole"]
```

The Pod uses configuration and a workload identity. A binding connects an identity to API
permissions. A RoleBinding grants permissions within its namespace, even when it references
a ClusterRole.

| Kind | Why and when to use it | How to configure it |
|---|---|---|
| **ConfigMap** | Supply non-secret configuration separately from the image. | Put values under `data` and consume them as environment variables or mounted files. Plan how application instances reload changes. |
| **Secret** | Supply credentials or sensitive configuration through the Kubernetes API. | Reference an existing Secret from environment variables or a mounted volume. Scope access, configure encryption at rest where applicable, and keep source credentials out of Git. |
| **Role** | Define namespaced API permissions. | List required API groups, resources, and verbs. Bind the role in the namespace. |
| **ClusterRole** | Define permissions for cluster-scoped resources or a reusable set of rules. | Bind namespaced permissions with a RoleBinding or grant across the cluster with a ClusterRoleBinding where needed. |
| **RoleBinding** | Grant permissions to a user, group, or ServiceAccount within one namespace. | Set `subjects` and reference a Role in the namespace or a ClusterRole. |
| **ClusterRoleBinding** | Grant a ClusterRole to subjects across the cluster. | Reference a ClusterRole and keep subjects narrowly scoped. |
| **Namespace** | Group application objects for naming, access control, and policy. | Create the namespace and configure the relevant RBAC, quotas, and policies. A namespace alone does not isolate network traffic. |
| **ResourceQuota** / **LimitRange** | Govern aggregate namespace usage or defaults and constraints for individual objects. | Apply ResourceQuota for totals or object counts. Use LimitRange to set container or Pod limits and defaults. |

[Configuration example](concepts.md#8-configuration-secrets-and-runtime-hardening) ·
[RBAC reference](https://kubernetes.io/docs/reference/access-authn-authz/rbac/)

## Storage, scaling, and platform resources

```mermaid
flowchart LR
    H["HorizontalPodAutoscaler"] -->|"adjusts desired replicas"| W["Deployment or StatefulSet"]
    W -->|"manages, directly or via ReplicaSet"| P["Pods"]
    B["PodDisruptionBudget"] -->|"selects Pods for eviction limits"| P
    N["Node"] -->|"runs scheduled Pods"| P
    P -->|"references for a volume"| PVC["PersistentVolumeClaim"]
    PVC -->|"requests storage using"| SC["StorageClass"]
    PVC <-->|"binds to"| PV["PersistentVolume"]
    VS["VolumeSnapshot"] -->|"takes a snapshot of"| PVC
```

HPA adjusts the target replica count. A disruption budget constrains eligible voluntary
evictions. Storage binds separately through the claim, so a replacement Pod can mount an
existing volume when the workload and storage configuration allow it.

| Kind | Why and when to use it | How to configure it |
|---|---|---|
| **PersistentVolumeClaim** | Request durable storage for a workload. | Specify requested size, access modes, and optionally a StorageClass. Reference the claim in the Pod's volumes and mount it in the container. |
| **PersistentVolume** | Represent backing storage bound to a claim. | Inspect the claim binding, CSI driver, topology, and reclaim policy. Let a provisioner create it dynamically when appropriate. |
| **StorageClass** | Define how a provisioner creates storage for claims. | Configure the provisioner, parameters, binding mode, and reclaim policy. Usually platform-managed. |
| **VolumeSnapshot** | Capture a point-in-time volume copy in a cluster with snapshot support. | Reference the source PVC and a compatible snapshot class. Verify CSI support, consistency, retention, and restore behavior. |
| **HorizontalPodAutoscaler** | Adjust workload replicas from observed demand. | Set `scaleTargetRef`, replica bounds, and metrics. Provide the required metrics pipeline. Coordinate ownership of the replica field. |
| **PodDisruptionBudget** | Limit simultaneous voluntary evictions during operations such as a node drain. | Select workload Pods and set `minAvailable` or `maxUnavailable`. Check whether the budget will let maintenance proceed. |
| **Node** | Represent a worker or control-plane machine and its scheduling state. | Inspect conditions, taints, labels, and allocatable capacity. Cluster management usually registers Nodes. |
| **CustomResourceDefinition** | Add a new Kubernetes API kind for a platform or operator. | Define versions, schema, and scope. An associated controller typically reconciles instances into a result. Installing the CRD makes the API available. |
| **ValidatingAdmissionPolicy** | Enforce rules on API writes, such as a required label. | Write validations, typically using CEL, and use a ValidatingAdmissionPolicyBinding to select where they apply. Verify compatibility and test the effect before enforcement. |

[Storage and scaling examples](concepts.md#10-storage-and-stateful-workloads) ·
[Custom resources](https://kubernetes.io/docs/concepts/extend-kubernetes/api-extension/custom-resources/) ·
[Validating admission policies](https://kubernetes.io/docs/reference/access-authn-authz/validating-admission-policy/)

### Admission, scope, and custom resources

```mermaid
flowchart LR
    API["API request"] -->|"checked before persistence"| AP["API server admission"]
    VPB["ValidatingAdmissionPolicyBinding"] -->|"selects where to apply"| VAP["ValidatingAdmissionPolicy"]
    VAP -->|"supplies validation rules"| AP
    N["Namespace"] -->|"scopes"| W["Workload objects"]
    Q["ResourceQuota and LimitRange"] -->|"constrain namespaced requests"| AP
    CRD["CustomResourceDefinition"] -->|"registers kind and schema"| CR["Custom resource instances"]
    OC["Operator controller"] -->|"watches and reconciles"| CR
    OC -->|"may manage"| W
```

Admission checks incoming writes. An operator reacts to objects that already exist and can
create or update related resources. Namespace scope limits where names and policies apply.

## Worked example — Which kinds does the orders system need?

1. A **Deployment** runs orders API Pods with readiness and liveness checks. The **Service** selects those Pods and exposes port 80, mapped to the application's port 8080. Both kinds are in the [orders manifest](concepts.md#5-worked-example-deploy-and-inspect-an-orders-service).
2. An **HTTPRoute** or **Ingress** routes external requests to the Service. **NetworkPolicy** constrains the gateway's backend connections and the orders Pods' egress. See the [external request diagram](concepts.md#external-client-to-application-pod).
3. A **ConfigMap** holds app settings, a **Secret** supplies database credentials, and a **ServiceAccount** identifies the workload when it needs API access. Add a **RoleBinding** only for the API permissions it requires.
4. A **CronJob** creates a nightly reconciliation **Job**. That Job creates its own Pod and reports success or failure separately from the API Deployment.
5. Add a **HorizontalPodAutoscaler** when demand varies and you have a usable metric. Add a **PodDisruptionBudget** when the API must retain enough replicas during voluntary node maintenance.

??? question "The Pods are ready, but the Service has no usable endpoints. Which objects do you inspect?"
    Compare the Service selector with Pod labels, then inspect the EndpointSlices, ready conditions,
    and port mapping. Changing the Deployment's replica count will not fix a selector mismatch.

## Related

- [Kubernetes architecture and deployment](concepts.md)
- [Pod, Job, and Helm templates](templates.md)
