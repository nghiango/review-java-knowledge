# Docker & Containerization Concepts

Docker packages an application and its runtime dependencies into a standardized container image. While containers share the host Linux kernel, they operate in isolated user spaces governed by Linux kernel primitives: namespaces, control groups (cgroups), and union file systems (overlay2).

---

## 1. Container Architecture & Filesystem Layers

A Docker image consists of a series of read-only layers stacked on top of each other. Each Dockerfile instruction (`FROM`, `COPY`, `RUN`) creates a new immutable layer.

```mermaid
flowchart TD
    ContainerLayer["Container Layer (Read-Write: ephemeral logs, temp files)"]
    AppLayer["Layer 4: Application Classes & Resources (Frequently modified)"]
    SnapshotLayer["Layer 3: Snapshot Dependencies (Occasionally modified)"]
    LoaderLayer["Layer 2: Spring Boot Loader (Rarely modified)"]
    DepsLayer["Layer 1: Third-Party Dependencies / Libraries (Rarely modified)"]
    BaseImage["Base Layer: Eclipse Temurin JRE Alpine (OS & JVM)"]

    ContainerLayer --> AppLayer
    AppLayer --> SnapshotLayer
    SnapshotLayer --> LoaderLayer
    LoaderLayer --> DepsLayer
    DepsLayer --> BaseImage
```

### Storage Drivers & Copy-on-Write (CoW)

- **Union Filesystem (overlay2)**: Docker merges all underlying image layers into a unified view. When a container runs, Docker places a thin, mutable **container layer** on top.
- **Copy-on-Write**: If a container process attempts to modify a file from a lower read-only layer, overlay2 copies the file up into the writable container layer before modifying it.
- **Cache Optimization**: Docker caches layers based on instruction text and file hashes. If a layer changes, **all subsequent layers are invalidated**. Therefore, slow-changing instructions (installing packages, copying dependency manifests) must appear early, while fast-changing code (compiling application sources) must appear last.

---

## 2. Spring Boot Layered JARs (`layertools`)

Traditional fat JARs package everything—dependencies, loader classes, and application code—into a single large archive (often 50–100MB). Whenever a developer modifies a single line of Java code, the entire fat JAR is rebuilt, forcing Docker to invalidate its layer cache and re-upload the entire 100MB layer to the container registry.

Spring Boot layered JARs solve this by separating the JAR archive into distinct logical layers:

```mermaid
flowchart LR
    FatJar["Standard Spring Boot Fat JAR (100MB)<br/>Re-uploads 100MB on every 1-line change"] -.->|extract| Layers["Spring Boot Layered JAR Layout"]
    Layers --> L1["1. dependencies (80MB, cached across builds)"]
    Layers --> L2["2. spring-boot-loader (1MB, rarely changes)"]
    Layers --> L3["3. snapshot-dependencies (5MB, changes on SNAPSHOT update)"]
    Layers --> L4["4. application (2MB, changes on every commit)"]
```

### Extracting Layers in Dockerfile

```dockerfile
# Extract layers from fat JAR
RUN java -Djarmode=layertools -jar app.jar extract

# Copy layers into final runtime image
COPY --from=builder /build/dependencies/ ./
COPY --from=builder /build/spring-boot-loader/ ./
COPY --from=builder /build/snapshot-dependencies/ ./
COPY --from=builder /build/application/ ./

# Launch using Spring Boot's JarLauncher
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
```

When code changes, only the tiny `application/` layer (~2MB) is invalidated and rebuilt. Registry pushes and Kubernetes image pull times drop from tens of seconds to sub-second durations.

---

## 3. JVM in Containers: cgroups & Memory Ergonomics

Historically (pre-Java 8u191 and Java 10), the JVM was unaware of container boundaries. `Runtime.getRuntime().maxMemory()` queried the host hardware's physical RAM rather than the container's cgroup memory limit. A JVM running in a 2GB container on a 64GB host assumed 64GB was available, allocating a default heap of 16GB (25% of 64GB) and triggering immediate kernel terminations.

Modern Java (Java 17 and Java 21) is fully container-aware and respects **cgroups v1 and cgroups v2**.

### The Total Memory Equation

Total container memory is **not** equal to heap size:

$$\text{Total Resident Memory (RSS)} = \text{Heap} + \text{Metaspace} + \text{Thread Stacks} + \text{Direct Byte Buffers} + \text{GC Structures} + \text{Code Cache} + \text{OS Overhead}$$

```mermaid
flowchart TD
    subgraph CgroupLimit["Container Cgroup Memory Limit: 4096 MB"]
        subgraph Heap["JVM Heap: ~3072 MB (75% MaxRAMPercentage)"]
            Eden["Eden / Survivor"]
            OldGen["Old Generation"]
        end
        subgraph NativeMem["Native & Off-Heap: ~1024 MB (25% Buffer)"]
            Meta["Metaspace (Class metadata, Spring beans)"]
            Stacks["Thread Stacks (1MB per platform thread)"]
            Direct["Direct Buffers (Netty socket buffers)"]
            GC["Garbage Collector Tables & CodeCache"]
        end
    end
```

### Why `-Xmx` Should Be Replaced with `-XX:MaxRAMPercentage`

- **Hardcoded `-Xmx` Trap**: Setting `-Xmx3g` inside a container with a 3.5GB limit leaves only 500MB for native memory. High concurrency, Metaspace growth, or Netty direct buffers push total RSS beyond 3.5GB, causing the Linux kernel **Out-Of-Memory (OOM) Killer** to terminate the container (`Exit Code 137`).
- **Container Ergonomics Standard**:
  ```bash
  -XX:MaxRAMPercentage=75.0 -XX:InitialRAMPercentage=50.0
  ```
  This automatically calculates max heap as 75% of the container's cgroup limit (e.g. 3GB for a 4GB container, 6GB for an 8GB container), guaranteeing a proportional 25% safety margin for off-heap allocations across varying deployment sizes.

---

## 4. Container Security: Non-Root Execution

Running containers as `root` (UID 0) violates the **Principle of Least Privilege**:
- If an attacker discovers a Remote Code Execution (RCE) vulnerability (e.g. Log4Shell, Spring4Shell, insecure deserialization) in an application running as root, the attacker executes arbitrary shell commands with root privileges inside the container namespace.
- Root inside the container can inspect mounted secrets, install malicious binaries, access unprotected Docker socket mounts (`/var/run/docker.sock`), or exploit kernel vulnerabilities (e.g. Dirty COW, runc escapes) to gain root control of the host machine.

### Hardening Container User Identity

```dockerfile
# Create unprivileged system user and group
RUN addgroup -S appgroup && adduser -S appuser -G appgroup

# Ensure application files are owned by the unprivileged user
COPY --chown=appuser:appgroup app.jar .

# Switch away from root
USER appuser:appgroup
```

In Kubernetes, enforce non-root execution via Security Contexts:
```yaml
securityContext:
  runAsNonRoot: true
  runAsUser: 10001
  allowPrivilegeEscalation: false
  readOnlyRootFilesystem: true
```

---

## 5. Signal Handling: PID 1 & Graceful Shutdown

When Docker stops a container (`docker stop <id>`) or Kubernetes evicts a pod, the orchestrator issues a `SIGTERM` signal, granting a grace period (default 10 seconds in Docker, 30 seconds in Kubernetes) for the process to terminate cleanly. If the process does not terminate within the grace period, the kernel issues an uncatchable `SIGKILL` (`kill -9`).

```mermaid
sequenceDiagram
    autonumber
    participant Orchestrator as Docker / Kubernetes
    participant Process as Container PID 1
    participant Spring as Spring Boot Application

    Orchestrator->>Process: Sends SIGTERM
    alt Exec Form: ENTRYPOINT ["java", "-jar", "app.jar"]
        Process->>Spring: Java is PID 1, receives SIGTERM immediately
        Spring->>Spring: Stop accepting new requests (readiness = false)
        Spring->>Spring: Complete in-flight HTTP requests & active transactions
        Spring->>Spring: Close HikariCP pools & Kafka listeners gracefully
        Spring-->>Orchestrator: Process exits cleanly (Exit Code 0)
    else Shell Form: ENTRYPOINT java -jar app.jar
        Process->>Process: /bin/sh is PID 1 (ignores SIGTERM)
        Note over Process,Spring: Java never receives SIGTERM! Keeps running!
        Orchestrator->>Orchestrator: Grace period expires (10s - 30s)
        Orchestrator->>Process: Sends SIGKILL (kill -9)
        Note over Spring: In-flight transactions aborted! Exit Code 137!
    end
```

### Shell Form vs Exec Form Entrypoints

- **Shell Form (`ENTRYPOINT java -jar app.jar`)**: Docker wraps the command in `/bin/sh -c "java -jar app.jar"`. The shell becomes PID 1. Standard shells do not forward signals to children, so the JVM never receives `SIGTERM`.
- **Exec Form (`ENTRYPOINT ["java", "-jar", "app.jar"]`)**: Java executes directly as PID 1, trapping `SIGTERM` and executing JVM shutdown hooks.

---

## 6. Docker Health Checks vs Kubernetes Probes

| Feature | Docker `HEALTHCHECK` | Kubernetes Liveness Probe | Kubernetes Readiness Probe |
|---|---|---|---|
| **Purpose** | Local daemon container health monitoring and Compose restart policies | Detects deadlocks or crashed processes requiring pod restart | Determines if pod is ready to accept incoming traffic |
| **Endpoint** | `/actuator/health/liveness` | `/actuator/health/liveness` | `/actuator/health/readiness` |
| **Failure Action** | Marks container `unhealthy` | Restarts container (`kubelet`) | Removes pod IP from Service `Endpoints` (no restart) |
| **Startup Phase** | `start-period` prevents premature failures | `startupProbe` disables liveness checks during startup | Fails until Spring context initialization completes |

In Docker Compose and standalone Docker environments, always define `HEALTHCHECK` to prevent traffic routing to half-booted containers:

```dockerfile
HEALTHCHECK --interval=10s --timeout=3s --start-period=30s --retries=3 \
  CMD wget --no-verbose --tries=1 --spider http://localhost:8080/actuator/health/liveness || exit 1
```


## Internals

Deep dive into the Linux kernel mechanics, control groups, signal traps, and storage drivers that power Docker containers running the HotSpot JVM.

---

### 1. Linux Kernel Namespaces & cgroups

Containers are not virtual machines; they are standard Linux processes isolated by kernel **namespaces** and constrained by **control groups (cgroups)**.

```mermaid
flowchart TD
    subgraph KernelPrimitives["Linux Kernel Isolation Primitives"]
        subgraph Namespaces["Namespaces (Isolation - What can I see?)"]
            PID["PID: Isolated process tree (app sees itself as PID 1)"]
            NET["NET: Dedicated network interfaces, loopback, IP, routing table"]
            MNT["MNT: Isolated mount points and root filesystem"]
            IPC["IPC: Isolated Inter-Process Communication & shared memory"]
            UTS["UTS: Dedicated hostname and domain name"]
            USER["USER: Maps container UID 0 to unprivileged host UID"]
        end
        
        subgraph Cgroups["Control Groups (Resource Limits - How much can I use?)"]
            CGMEM["memory.max / memory.limit_in_bytes: Resident Set Size limit"]
            CGCPU["cpu.max / cpu.cfs_quota_us: CPU bandwidth quota and period"]
            CGIO["io.max: Disk read/write IOPS and byte limits"]
        end
    end
```

#### cgroups v1 vs cgroups v2

Modern Linux distributions (RHEL 9, Ubuntu 22.04+, Debian 11+, Amazon Linux 2023) use **cgroups v2** (unified hierarchy):

| Dimension | cgroups v1 | cgroups v2 |
|---|---|---|
| **Hierarchy** | Multiple orthogonal hierarchies per controller (`/sys/fs/cgroup/memory`, `/sys/fs/cgroup/cpu`) | Single unified hierarchy (`/sys/fs/cgroup/`) |
| **Memory File** | `/sys/fs/cgroup/memory/memory.limit_in_bytes` | `/sys/fs/cgroup/memory.max` |
| **Memory Pressure** | Separate swap accounting, coarse notifications | Integrated memory pressure stall metrics (`memory.pressure`) |
| **JVM Support** | Java 8u191+, Java 10+ | Java 11.0.16+, Java 17+, Java 21+ |

---

### 2. JVM Container Awareness & Ergonomics Calculation

When the HotSpot JVM boots up inside a Linux container, `osContainer_linux.cpp` queries the filesystem to inspect cgroup parameters:

```mermaid
sequenceDiagram
    autonumber
    participant JVM as HotSpot JVM Startup
    participant Cgroup as /sys/fs/cgroup/ (cgroups v2)
    participant Kernel as Linux Kernel

    JVM->>Cgroup: Reads memory.max
    alt Value < Physical Host RAM
        Cgroup-->>JVM: Returns container limit (e.g. 2147483648 bytes = 2GB)
        JVM->>JVM: Sets effective physical memory = 2GB
    else Value is "max" (no limit set)
        Cgroup-->>JVM: Returns "max"
        JVM->>Kernel: Reads host /proc/meminfo
        Kernel-->>JVM: Returns total host RAM (e.g. 64GB)
        JVM->>JVM: Sets effective physical memory = 64GB
    end

    JVM->>Cgroup: Reads cpu.max (quota and period)
    Cgroup-->>JVM: Returns quota / period (e.g. 200000 / 100000 = 2.0 CPUs)
    JVM->>JVM: Sets Runtime.getRuntime().availableProcessors() = 2
    JVM->>JVM: Sizes GC worker threads & ForkJoinPool.commonPool() based on 2 CPUs
```

#### JVM Flags for Container Sizing

To inspect how the JVM calculates its boundaries:

```bash
# Print container detection and ergonomics calculation:
java -XshowSettings:system -version

# Print calculated heap sizes:
java -XX:+PrintFlagsFinal -version | grep -E "MaxHeapSize|InitialHeapSize"
```

Default sizing without flags:
- Max Heap (`MaxRAMPercentage`): defaults to **25%** of available memory.
- If a container is given 2GB of RAM, default max heap is only **500MB**!
- Explicitly set `-XX:MaxRAMPercentage=75.0` to utilize 1.5GB of the 2GB container limit for heap.

---

### 3. The Anatomy of Linux OOM Killer (Exit Code 137)

When a container exceeds its cgroup memory limit (`memory.max`), the Linux kernel does not allow memory allocation to fail with an error; it invokes the **Out-Of-Memory (OOM) Killer**.

```mermaid
flowchart TD
    Alloc["JVM Native Allocation (DirectByteBuffer, Metaspace, GC, Thread)"] --> Check{"Does Total Container RSS exceed memory.max?"}
    Check -->|No| Success["Memory allocated successfully"]
    Check -->|Yes| KernelOOM["Linux Kernel cgroup OOM Killer Activated"]
    
    KernelOOM --> OOMScore["Calculates badness score for all processes in cgroup"]
    OOMScore --> KillProcess["Kernel dispatches SIGKILL (Signal 9) to PID 1"]
    KillProcess --> AbruptExit["Container terminates instantaneously: Exit Code 128 + 9 = 137"]
    
    subgraph WhatDoesNOTHappen["What NEVER Happens on Kernel OOM Kill:"]
        NoCatch["No Java OutOfMemoryError is thrown"]
        NoHook["No JVM Shutdown Hooks are executed"]
        NoDump["No -XX:+HeapDumpOnOutOfMemoryError is generated"]
        NoLog["No application log entries are written"]
    end
```

#### How to Confirm an OOM Kill

Since the JVM cannot log its own death, inspect host and container kernel logs:

```bash
# Docker:
docker inspect <container-id> --format '{{.State.OOMKilled}}' # returns: true
docker inspect <container-id> --format '{{.State.ExitCode}}'   # returns: 137

# Linux Kernel dmesg:
dmesg -T | grep -i oom
# Outputs: Memory cgroup out of memory: Killed process 41258 (java) total-vm:4582100kB, anon-rss:2096128kB
```

---

### 4. PID 1, Zombie Reaping, and Signal Trapping

In Unix-like systems, **PID 1** (`init` or `systemd`) has two special responsibilities:
1. **Adopting and Reaping Orphan Processes**: When a child process terminates, it becomes a "zombie" (`<defunct>`) until its parent calls `wait()` or `waitpid()`. If the parent dies, PID 1 adopts the child and reaps its exit status. Without a proper PID 1, zombie processes accumulate and exhaust the host OS process table (`PID limit reached`).
2. **Signal Handling**: By default, the Linux kernel protects PID 1 from unintended termination. Unlike ordinary processes, PID 1 **ignores all signals** for which it has not installed an explicit signal handler.

```mermaid
flowchart LR
    subgraph Bad["Shell Form: PID 1 = /bin/sh"]
        Docker1["docker stop"] -->|SIGTERM| ShellPID1["PID 1: /bin/sh<br/>(No handler installed -> IGNORED!)"]
        ShellPID1 -.->|Signal NOT forwarded| ChildJava["PID 12: java -jar app.jar<br/>(Keeps executing normally)"]
        Docker1 -.->|10s Timeout expires| SIGKILL1["docker sends SIGKILL -> Dead!"]
    end

    subgraph Good["Exec Form: PID 1 = java"]
        Docker2["docker stop"] -->|SIGTERM| JavaPID1["PID 1: java process<br/>(HotSpot installs SIGTERM signal handler)"]
        JavaPID1 --> Graceful["Runs Spring Boot Shutdown Hooks<br/>Exits cleanly with Code 0"]
    end
```

#### The Role of `tini` / `dumb-init`

If a container must run bash scripts, background processes, or profiling agents alongside Java, wrapping the entrypoint in `tini` provides guaranteed signal forwarding and zombie reaping:

```dockerfile
# Install tini in Alpine
RUN apk add --no-cache tini
ENTRYPOINT ["/sbin/tini", "--", "java", "-jar", "app.jar"]
```

---

### 5. Overlay2 Storage Driver Internals

Docker's `overlay2` storage driver implements union mounts using Linux kernel overlayfs:

```text
/var/lib/docker/overlay2/
├── <layer-id-1>/diff/       ← Read-only base JRE layer
├── <layer-id-2>/diff/       ← Read-only dependency layer
├── <layer-id-3>/diff/       ← Read-only application code layer
├── <container-id>/
│   ├── diff/               ← UpperDir: Mutable container layer (writes happen here)
│   ├── work/               ← WorkDir: Internal staging for copy-on-write
│   └── merged/             ← MergedDir: Unified view mounted to container /
```

- When the application creates or appends to a file, it is written exclusively to `UpperDir`.
- Deleting a file from a lower layer creates a special **whiteout device file** (`c 0 0`) in `UpperDir`, masking the file from the merged view without altering the underlying immutable layer.
- **Production Tip**: Never write high-throughput application logs or persistent database files to the container layer (`UpperDir`). The copy-on-write overhead degrades disk I/O performance; always mount Docker **volumes** or bind mounts for database data and logs.
