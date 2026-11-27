# Senior Engineering Concepts & Mental Models

Senior engineers lead through influence, architectural clarity, and engineering rigor. This page details the core frameworks and mental models required to evaluate decisions, guide teams, and maintain production health.

---

## 1. Architecture Decision Records (ADRs) & RFCs

An **Architecture Decision Record (ADR)** is a lightweight document that captures a significant architectural choice, the context in which it was made, the alternatives considered, and its consequences.

```mermaid
stateDiagram-v2
    [*] --> Draft : Idea / Spike
    Draft --> Proposed : RFC Review Period
    Proposed --> Accepted : Consensus / Decider Approval
    Proposed --> Rejected : Insufficient ROI / Unviable Trade-off
    Accepted --> Superseded : Replaced by Newer ADR
```

### The Michael Nygard Structure
A standard ADR contains:

1. **Title**: Numbered and descriptive (e.g., `ADR 004: Adopt Modular Monolith over Microservices`).
2. **Status**: `Draft`, `Proposed`, `Accepted`, `Rejected`, or `Superseded`.
3. **Context**: The business, organizational, and technical forces driving the decision. Must include concrete metrics (QPS, latency SLOs, team size, budget).
4. **Decision**: What we decided to do, phrased actively ("We will...").
5. **Considered Alternatives**: Real, viable alternatives evaluated against clear decision drivers.
6. **Consequences**:
   - **Positive**: What becomes easier or faster.
   - **Negative**: What becomes harder, more expensive, or slower (trade-offs).
   - **Neutral**: What stays unchanged.

---

## 2. Code Review as Mentorship

Code reviews serve two primary functions:

1. **Defensive Quality Gate**: Catching architectural flaws, security vulnerabilities (SQLi, IDOR), concurrency race conditions, and unhandled failure paths before production.
2. **Knowledge Sharing & Mentorship**: Leveling up teammates, reinforcing domain idioms, and establishing shared engineering norms.

```mermaid
flowchart TD
    subgraph Mechanical Automation in CI
        A1[Formatting & Linter Spotless / Checkstyle]
        A2[Static Analysis Error Prone / SonarQube]
        A3[Unit & Integration Tests]
    end

    subgraph Human Review Bandwidth
        B1[Business Invariant Verification]
        B2[Architecture & Boundary Compliance]
        B3[Concurrency & Failure Recovery Semantics]
        B4[Mentorship & Knowledge Transfer]
    end

    A1 & A2 & A3 -->|Passes Automated Gates| B1 & B2 & B3 & B4
```

### Conventional Comments Specification
To eliminate ambiguity, high-performing engineering teams prefix review comments with explicit labels:

| Label | Meaning | Blocks Merge? |
|---|---|---|
| `blocking:` | Critical defect: security flaw, data corruption, concurrency bug, missing test. | **Yes** |
| `suggestion:` | Proposed improvement: cleaner idiom, better readability, non-critical refactor. | No |
| `question:` | Clarification request: seeking to understand why an approach was chosen. | No |
| `nit:` | Minor detail: grammar in comments, tiny style preference. | No |
| `praise:` | Positive reinforcement: highlighting excellent design, thorough tests, or clean code. | No |

### Parkinson's Law of Triviality (Bikeshedding)
The time spent debating an issue is inversely proportional to its importance. Engineers will argue for hours over variable names or bracket placement (trivial) while skimming over complex distributed transactions (critical). Automate the trivial so humans focus on the critical.

---

## 3. Technical Debt Management

Technical debt, first coined by Ward Cunningham, is the implied cost of additional rework caused by choosing an easy or fast solution now instead of a better approach that would take longer.

### Martin Fowler's Technical Debt Quadrant

| Dimension | Prudent (Thoughtful) | Reckless (Careless) |
|---|---|---|
| **Deliberate** | *"We must ship now to secure funding; we will refactor the billing adapter in Q3."* | *"We don't have time for unit tests or architecture boundaries; just get it out."* |
| **Inadvertent** | *"Now that we have 10M users, we realize this domain model should have been two separate aggregates."* | *"What is an SQL injection or thread safety?"* |

### Principal vs. Interest
- **Principal**: The engineering effort required to refactor the code to the target architecture.
- **Interest**: The ongoing penalty paid on every sprint in the form of slower feature velocity, frequent regressions, prolonged onboarding, and recurring production incidents.
- **Decision Rule**: Only pay down technical debt when the accumulated *interest* exceeds the cost of paying the *principal*, or when the debt blocks a strategic business initiative.

---

## 4. Incident Response & Blameless Post-Mortems

In complex sociotechnical systems, failure is inevitable. High-reliability organizations (HROs) treat failures as learning opportunities rather than moral failings.

```mermaid
sequenceDiagram
    autonumber
    actor Customer as Customer / Telemetry
    participant Pager as PagerDuty
    participant IC as Incident Commander
    participant Ops as Operations / DBA
    participant Comm as Communications Lead
    participant Stakeholders as Executive Stakeholders

    Customer->>Pager: SLO Breach Alert (p99 > 2s)
    Pager->>IC: Page Incident Commander
    IC->>Ops: Convene Bridge & Assign Triage Tasks
    IC->>Comm: Establish 20-min Update Cadence
    Comm->>Stakeholders: Post Status Update #1
    Ops->>IC: Root Cause Identified: Locked Query
    IC->>Ops: Approve Mitigation: pg_terminate_backend
    Ops-->>IC: Database Healthy, Error Rate 0%
    IC->>Comm: Declare Incident Mitigated
    Comm->>Stakeholders: Final Resolution Notice
```

### Blameless Culture (John Allspaw & Dr. Sidney Dekker)

- **The "First Story"**: Superficial, blame-oriented explanation attributing failure to human error ("Engineer forgot to add an index").
- **The "Second Story"**: Systemic investigation of the tools, processes, cognitive loads, and organizational pressures that made the engineer's action make sense at the time.
- **The Swiss Cheese Model (James Reason)**: Accidents occur when holes in multiple layers of defense (lack of staging volume, lack of automated query timeouts, missing CI schema validation, direct production access) align simultaneously.

---

## 5. Engineering Estimation & Scope Negotiation

Estimation is forecasting under uncertainty, not a binding contractual guarantee.

### The Cone of Uncertainty
At project inception, actual delivery time varies by a factor of $0.25\times$ to $4.0\times$. As architecture is proven, spikes are completed, and initial user stories are delivered, the variance narrows towards $1.0\times$.

```mermaid
flowchart LR
    A[Initial Idea: 0.25x - 4.0x Uncertainty] --> B[Architecture & ADR: 0.5x - 2.0x]
    B --> C[Spike & Proof of Concept: 0.8x - 1.25x]
    C --> D[Active Sprint Delivery: 0.9x - 1.1x]
```

### PERT Three-Point Estimation

$$E = \frac{O + 4M + P}{6}$$

Where:

- $O$ = Optimistic estimate (everything goes right)
- $M$ = Most likely estimate
- $P$ = Pessimistic estimate (edge cases, flaky dependencies, blockers emerge)
- Standard Deviation: $\sigma = \frac{P - O}{6}$

---

## 6. Disagreements, Consensus & Mentorship

### "Disagree and Commit" (Andy Grove)
When technical decisions reach an impasse, endless debate paralyzes delivery. Senior engineers:

1. Ensure all voices and evidence are heard.
2. If consensus cannot be reached, the designated decision-maker (Tech Lead or Architecture Owner) decides.
3. Once decided, everyone commits 100% to making the chosen solution succeed. Sabotaging or saying "I told you so" violates senior engineering ethics.

### The SBI Mentoring Feedback Model
When coaching junior engineers:

- **Situation**: Specific anchor in time and space (*"In yesterday's PR #104..."*).
- **Behavior**: Observable action, not character judgment (*"...the database query concatenated raw strings rather than using parameterized inputs..."*).
- **Impact**: Real-world consequence (*"...which creates an SQL injection vulnerability and blocks our security compliance audit."*).
- **Alternative**: Constructive forward path (*"Let's switch to Spring's JdbcClient to automate parameter binding."*).


## Internals

This page details the internal processes, metrics, SLAs, and governance structures that turn abstract engineering principles into repeatable organizational habits.

---

### 1. Enterprise ADR Schema & RFC Governance

Large engineering organizations use a structured RFC (Request for Comments) workflow before writing code for major architectural changes.

#### The RFC Lifecycle

```mermaid
flowchart TD
    A[Author drafts RFC in Git Repo] --> B[Technical Review Period 7-14 days]
    B --> C{Cross-Team Feedback}
    C -->|Unresolved Blockers| D[Architectural Working Group / SPIKE]
    D --> B
    C -->|Concerns Addressed| E[Decider Sign-Off: Tech Lead + Staff Engineer]
    E --> F[Convert to Accepted ADR]
    F --> G[Codify in Backlog & ArchUnit Rules]
```

#### Mandatory Sections of an Enterprise ADR

1. **Metadata Header**:

   - `ID`: Unique monotonic integer (e.g., `ADR-004`).
   - `Title`: Short active statement.
   - `Status`: `Proposed` | `Accepted` | `Rejected` | `Superseded by ADR-XXX`.
   - `Deciders`: List of accountable owners.
   - `Date`: ISO-8601 date.
2. **Context & Problem Statement**:

   - Business objective and current operational metrics.
   - Constraints: budget, timeline, team headcount, compliance (SOC2, PCI-DSS).
3. **Decision Drivers**:

   - Prioritized forces (e.g. 1. Low operational complexity, 2. Developer iteration speed, 3. Throughput).
4. **Options Evaluated**:

   - Minimum of 3 viable approaches.
   - Trade-off matrix comparing against decision drivers.
5. **Decision & Rationale**:

   - Why the winning option was chosen over alternatives.
6. **Consequences & Failure Scenarios**:

   - Explicit negative consequences.
   - Rollback strategy if the decision fails to deliver expected outcomes.

---

### 2. Incident Command System (ICS) for Engineering

During Sev-1 outages, standard team hierarchies dissolve in favor of the **Incident Command System (ICS)**:

```mermaid
flowchart TD
    subgraph Incident Command Structure
        IC[Incident Commander IC\nCoordinates & Makes Decisions]
        OPS[Operations / Tech Lead\nExecutes Diagnostics & Fixes]
        COMM[Communications Lead\nUpdates Stakeholders & Customers]
        SCRIBE[Incident Scribe\nLogs Timestamped Actions]
    end

    IC --> OPS
    IC --> COMM
    IC --> SCRIBE
```

#### The 3 Golden Rules of Incident Response
1. **Mitigate First, Root-Cause Later**:
   - The primary goal of incident response is restoring customer service (failover, rollback, restart, traffic shedding).
   - Deep-dive debugging and permanent code refactoring belong in the post-mortem, never during active outage triage.
2. **One Voice (The Incident Commander)**:
   - Only the IC directs actions on the incident bridge.
   - Prevents three engineers from executing conflicting production changes simultaneously.
3. **Dedicated Communications Cadence**:
   - Internal stakeholders (support, executive leadership, sales) must be updated every **15 to 30 minutes**, regardless of whether new technical progress has been made.
   - Silence generates panic and invites executive micromanagement into the technical bridge.

---

### 3. Pull Request Review Mechanics & SLAs

High review velocity prevents merge queues, stale branch conflicts, and developer context switching.

#### Pull Request Sizing & Defect Rate
Research across tech companies shows a direct correlation between PR size and review thoroughness:

| PR Size (Lines of Code Changed) | Review Time | Defect Density Detected | Review Quality |
|---|---|---|---|
| **< 200 lines** | < 15 minutes | High (catches deep design & concurrency bugs) | **Thorough** |
| **200 – 400 lines** | 30–45 minutes | Moderate | Good |
| **400 – 800 lines** | > 90 minutes | Low (rubber-stamp syndrome begins) | Superficial |
| **> 1,000 lines** | "Looks good to me" | Near Zero (subtle bugs guaranteed to slip through) | **Extremely Poor** |

#### Standard Engineering SLAs
- **First Review Response**: Within **4 business hours** (maximum 24 hours).
- **PR Lifetime**: Merged or closed within **48 hours** of opening.
- **Automated Pre-Flight Gates**: Spotless, ArchUnit, Error Prone, and Unit tests must execute in CI in **under 3 minutes** before notifying human reviewers.

---

### 4. DORA Metrics & Engineering Health

The DevOps Research and Assessment (DORA) framework identifies 4 key metrics that predict organizational software delivery performance:

```mermaid
quadrantChart
    title DORA Performance Quadrants
    x-axis Low Deployment Frequency --> High Deployment Frequency
    y-axis High Failure Rate & MTTR --> Low Failure Rate & MTTR
    quadrant-1 Elite Performers
    quadrant-2 High Delivery / Unstable
    quadrant-3 Low Performers
    quadrant-4 Stable / Infrequent Releases
    "Top Tech Tier": [0.85, 0.85]
    "Traditional Enterprise": [0.25, 0.35]
```

#### The 4 DORA Metrics Benchmarks

| Metric | Definition | Elite Performers | Low Performers |
|---|---|---|---|
| **Deployment Frequency** | How often code is deployed to production. | Multiple times per day (on-demand) | Once per month to once every 6 months |
| **Lead Time for Changes** | Time from commit to running in production. | Less than 1 hour | More than 1 month |
| **Change Failure Rate (CFR)** | Percentage of deployments causing a degradation or outage. | **0% – 15%** | **46% – 60%** |
| **Mean Time to Restore (MTTR)** | Time required to restore service after an incident. | Less than 1 hour | One week to one month |
