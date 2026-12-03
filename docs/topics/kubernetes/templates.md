# Kubernetes and Helm templates

For manifest kinds such as Service, Deployment, CronJob, and StatefulSet, see [Kubernetes resource kinds](resource-kinds.md).

Several APIs use the word *template*. Start by asking **who consumes it, what it creates, and when it runs**. Kubernetes controllers use templates to create objects in the cluster. Helm and Kustomize produce manifests before those objects reach the API server.

| Template or mechanism | Why and when | How it is used |
|---|---|---|
| **Pod template** | Give every replica or task the same containers, labels, probes, resources, and mounts. | Set `spec.template` in a Deployment, ReplicaSet, StatefulSet, DaemonSet, or Job. The workload controller uses it to create Pods, directly or through a ReplicaSet. |
| **Standalone PodTemplate** | Store a namespaced Pod blueprint for a tool or custom controller designed to read it. | Create a core `v1` object with `kind: PodTemplate` and a top-level `template`. Apply it only when you have a consumer. Kubernetes does not create Pods from it automatically. |
| **CronJob Job template** | Repeat a batch operation on a schedule while keeping Job retry and completion settings together. | Set `spec.jobTemplate` on a CronJob. Each scheduled Job gets its own `spec.template` for Pods. |
| **StatefulSet volume claim templates** | Give each stable replica its own storage claim. | Add `spec.volumeClaimTemplates`. Mount the claim template's name in the Pod template. |
| **Generic ephemeral volume claim template** | Give an individual Pod temporary storage from a StorageClass, for example scratch space for an export. | Set `volumes[].ephemeral.volumeClaimTemplate` in the Pod spec. The generated claim is tied to that Pod's lifecycle. |
| **ResourceClaimTemplate** | Request a separate dynamically allocated device for a Pod, such as a GPU through a DRA driver. | Define a `ResourceClaimTemplate`, reference it through `spec.resourceClaims[].resourceClaimTemplateName`, and declare the claim on the container that needs it. |
| **PodGroup templates** | Coordinate scheduling for workloads such as distributed jobs that need a minimum number of workers together. | Where the Workload API is enabled, define `spec.podGroupTemplates` on a Workload. Its controller creates PodGroups. Check your cluster's version and feature gates. |
| **Helm chart templates** | Package an application for multiple releases or environments with different inputs. | Put resource manifests and named helpers under `templates/`. Render them with values and release context. |
| **Kustomize overlays** | Reuse a concrete set of YAML resources with small environment-specific changes. | Reference a base and apply patches or generators in a `kustomization.yaml`. Build with `kubectl kustomize`. |

Custom operators can define their own template fields in CRDs. The operator's contract determines which objects those fields create and when they are reconciled. [Pod templates](https://kubernetes.io/docs/concepts/workloads/pods/#pod-templates) · [Kubernetes custom resources](https://kubernetes.io/docs/concepts/extend-kubernetes/api-extension/custom-resources/) · [Workload API](https://kubernetes.io/docs/concepts/workloads/workload-api/)

## Pod templates — change how future Pods run

The orders Deployment has a selector and a matching Pod template. The template's `metadata.labels`
identify Pods, while its `spec` describes what to run. Update the image or probes inside the
template to roll out a new revision. Changing only the replica count scales the current
configuration. Existing Pods are replaced as the rollout progresses. For StatefulSets and
DaemonSets, check the update strategy to see when replacements happen.

Use a Deployment for an HTTP service, a DaemonSet for a node agent, a StatefulSet for stable
replica identity, and a Job for work that finishes. Usually you declare the higher-level
workload and let its controller create the lower-level resources. See the
[orders Deployment manifest](concepts.md#5-worked-example-deploy-and-inspect-an-orders-service).
[Kubernetes workload controllers](https://kubernetes.io/docs/concepts/workloads/controllers/)

## Job templates — schedule repeatable work

This CronJob creates a Job at 02:00 UTC. Notice the two layers. `jobTemplate.spec` sets the
retry and deadline policy for each Job. The inner `template.spec` sets the image, arguments,
and Pod restart policy. `Forbid` limits overlap between Jobs created by this CronJob. Design
reconciliation to be idempotent because scheduling and execution can be repeated. Template
changes apply to newly created Jobs.

```yaml
--8<-- "modules/24-docker/examples/kubernetes/templates/cronjob.yaml"
```

Use a plain Job when you need one controlled run. To run the saved template once in an
authorized sandbox, use `kubectl create job orders-reconcile-once --from=cronjob/orders-reconcile`
after replacing the example image and applying the CronJob. [Kubernetes CronJobs](https://kubernetes.io/docs/concepts/workloads/controllers/cron-jobs/)

## Volume claim templates — decide who owns the data

=== "StatefulSet storage"

    Each ledger replica gets its own claim, such as `data-ledger-0`. A replacement Pod for the
    same replica normally reuses its claim. Choose this for stable per-replica data. Check the
    StatefulSet PVC retention policy, StorageClass and PV reclaim policy before scaling down
    or deleting the workload. Replication and recovery are responsibilities of the application
    and storage design.

    ```yaml
    --8<-- "modules/24-docker/examples/kubernetes/templates/statefulset.yaml"
    ```

=== "Per-Pod scratch storage"

    The export Job gets a PVC-backed scratch volume under `/scratch`. Use it when temporary
    storage needs a particular capacity or StorageClass. Kubernetes owns the generated claim
    through the Pod, so deleting the Pod triggers claim cleanup. Publish final results to a
    durable destination. Use `emptyDir` when node-local scratch is sufficient, or reference an
    existing PVC when you need to manage the claim independently.

    ```yaml
    --8<-- "modules/24-docker/examples/kubernetes/templates/ephemeral-job.yaml"
    ```

Both examples rely on a suitable default StorageClass unless you set `storageClassName`.
Replace the example images and verify storage provisioning in a sandbox before applying.
[StatefulSets](https://kubernetes.io/docs/concepts/workloads/controllers/statefulset/) ·
[Generic ephemeral volumes](https://kubernetes.io/docs/concepts/storage/ephemeral-volumes/#generic-ephemeral-volumes)

## Device and scheduling templates

- **ResourceClaimTemplate.** Choose this when replicas need individually allocated devices.
  Define device requests against a `DeviceClass`, then reference the template in the Pod spec
  and the local claim name in the container's `resources.claims`. With a regular per-Pod
  reference, Kubernetes creates a claim for the Pod and cleans it up when the Pod is deleted.
  The cluster needs a compatible DRA driver and device inventory. For a claim managed
  independently of Pod creation, reference an existing `ResourceClaim` directly.
  [ResourceClaimTemplate example](https://kubernetes.io/docs/tasks/configure-pod-container/assign-resources/access-dra-device-metadata/#access-device-metadata-with-a-resourceclaimtemplate)
- **PodGroupTemplate.** Choose this when independently scheduling workers can leave a
  distributed task waiting indefinitely for peers. A Workload's `spec.podGroupTemplates`
  can define a gang policy with a minimum count. A workload controller creates a PodGroup
  using the policy, and the scheduler schedules the group's Pods using that policy.
  This requires the relevant API and controller support in the cluster. For example,
  check whether the scheduler can place at least four workers together for a job that
  needs four to make progress. [Workload API](https://kubernetes.io/docs/concepts/workloads/workload-api/)

## Helm and Kustomize — produce manifests before applying them

The sample Helm chart combines default values, optional overrides, release metadata, and
Go templates. Resource templates render objects such as Deployments. Named templates
in `_helpers.tpl` are reusable fragments. Here the helper prints the same labels for the
selector and Pod template, so they continue matching.

```yaml
--8<-- "modules/24-docker/examples/kubernetes/templates/orders-chart/values.yaml"
```

```gotemplate
--8<-- "modules/24-docker/examples/kubernetes/templates/orders-chart/templates/deployment.yaml"
```

From the repo root, run `helm lint modules/24-docker/examples/kubernetes/templates/orders-chart`.
Then run `helm template orders modules/24-docker/examples/kubernetes/templates/orders-chart --set replicaCount=3`.
Expect a Deployment named `orders`, three replicas, and matching selector and Pod labels.
The `helm template` command renders locally. If you install the rendered configuration with Helm
or apply it separately, the Deployment controller starts reconciling the resulting object.
The chart focuses on rendering. Use the complete orders manifest for the probe and runtime lab.

Use Helm when you need a reusable chart with release values. Use Kustomize when your manifests
are already concrete YAML and you want small changes across environments. Compare with
`kubectl kustomize modules/24-docker/examples/kubernetes`, which builds the orders example from
resources and patches. Review the final objects with either tool.
[Helm charts](https://helm.sh/docs/topics/charts/) · [Helm named templates](https://helm.sh/docs/chart_template_guide/named_templates/) ·
[Kustomize](https://kubernetes.io/docs/tasks/manage-kubernetes-objects/kustomization/)

??? question "Why did updating a CronJob template leave the current Job unchanged?"
    The CronJob used the old template when it created that Job. A later CronJob change applies
    to Jobs created afterward. Inspect the Job's own Pod template to see exactly what it runs.

??? question "When should two replicas use different claims instead of one shared PVC?"
    Use distinct claims when each replica owns its own data, such as a StatefulSet member with
    local state. Use shared storage only when the access mode, storage driver, and application
    concurrency model support it.

## Related

- [Kubernetes cluster architecture and deployment](concepts.md)
- [Storage and stateful workloads](concepts.md#10-storage-and-stateful-workloads)
