# Agent Context — Concepts

!!! info "Discipline track (`ai-augmented-dev`)"

## 1. What is Agent Context?

**Agent context** is the information supplied to a coding agent's model when making decisions, including system instructions, the current prompt, conversation history, repository guidance, retrieved files and tool outputs.

Not everything the agent can access is necessarily loaded into its active context. Context engineering determines which information should be loaded, retained, retrieved or summarized at each stage of task execution.

Persistent steering context, such as AGENTS.md and repository rules, reduces the need to repeat project conventions in every task prompt.

The distinction that matters: a **prompt** is the task instruction; **context** is everything
around it — much of it persistent (`AGENTS.md`, rules), some of it assembled per task (which
files the agent loads this session). Get the context right and each prompt can be short;
get it wrong and every prompt has to re-explain the world.

### Context vs state (and the other often-confused terms)

"Context" is frequently conflated with adjacent concepts that have different lifetimes:

| Concept | Example | Lifetime |
|---|---|---|
| **Context** | Loaded AGENTS.md instructions | Model execution |
| **Knowledge** | Architecture documentation | Long-term |
| **Memory** | Previously learned preferences | Across sessions, when supported |
| **State** | Current task progress, modified files | Task execution |
| **Capability** | Shell, MCP, database tools | Environment configuration |
| **Permission** | Allowed filesystem or network access | Runtime policy |
| **Artifact** | Generated code, tests, plans | Persisted output |

The distinctions have teeth: an agent can **have knowledge without it being in context**
(available ≠ loaded); **have a capability without permission** to use it (a shell tool exists
vs may it run); and **lose conversation context while its filesystem modifications remain**
(the state outlives the context that produced it). These matter when managing long-running
tasks, parallel agents, and interrupted sessions.

## 2. Context Engineering vs Prompt Engineering

Related disciplines with a porous boundary — the axis isn't "one message vs persistent," it's
*what you're engineering*:

| | Prompt engineering | Context engineering |
|---|---|---|
| Object | The instruction itself — phrasing, structure, examples | The information environment the instruction lands in |
| Question | "How do I phrase this task?" | "What should the agent know/have loaded to do it?" |
| Artifacts | Task prompts — but also **persistent** ones: system prompts, shared prompt/template libraries | `AGENTS.md`, rules, skills, hooks, config — and **per-task** assembly: which files/memory/tools get loaded *this* session |
| Failure | Ambiguous task → wrong output | Missing/stale/overloaded context → generic, drifting, or drowned output |

Both can be per-task *or* durable: a shared prompt template is prompt engineering that
persists; assembling which files the agent loads for this task is context engineering that
doesn't. The discipline differs by *object*, not by lifetime — prompt engineering shapes the
instruction; context engineering shapes everything around it (see
[context-engineering (ai-apps)](../../ai-apps/context-engineering/index.md) for the API-side
counterpart).

## 3. Context Scope and Instruction Precedence

Two different axes are easy to conflate:

**Instruction authority** — which instruction *wins* when instructions conflict. An
illustrative hierarchy:

```mermaid
flowchart TD
    SYS["system / platform policy<br/>'never expose credentials'"]
    DEV["application / developer<br/>tool + repo conventions"]
    USR["user instructions<br/>the task prompt"]
    DATA["untrusted data<br/>repo content, logs, tool output"]
    SYS --> DEV --> USR --> DATA
```

**Context scope** — where a rule *applies* (broad → narrow):

```mermaid
flowchart LR
    G["user / global<br/>~/.codex, ~/.config — all repos"]
    R["repository<br/>AGENTS.md — this project"]
    M["module / directory<br/>scoped rules"]
    T["session / task<br/>this run's instructions"]
    G --> R --> M --> T
```

Scope and authority are independent — the most *specific* instruction isn't the most
*authoritative*:

| Source | Instruction |
|---|---|
| System policy | Never expose credentials |
| Repository context | Use constructor injection |
| Module context | Use PostgreSQL for persistence |
| User prompt | Implement the payment service |

The user prompt is the most specific task instruction, but it **cannot override** the system
security restriction — specificity refines, it doesn't grant authority.

The safe generalizations: **context scope determines where an instruction applies; instruction
precedence determines which wins on conflict; more specific instructions may refine broader
ones *when permitted* by the agent's hierarchy.** Exact precedence and discovery behavior
differ across tools (Codex, Claude Code, Cursor, Devin) — don't assume one universal order;
check the specific tool's docs.

Scope is also blast radius: repo context is shared and reviewed; user config is personal; the
prompt is one-off. Put a rule at the wrong scope and either nobody else gets it (too narrow)
or it becomes an accidental team constraint (too broad).

## 4. AGENTS.md — Repository Operating Manual

This repo's own `AGENTS.md` is the canonical example. What belongs in it:

- **Stack & non-negotiables** — versions, banned libraries, structural rules.
- **Commands** — how to build/test/verify (`./gradlew build`, `mkdocs build --strict`).
- **Conventions** — naming, package layout, file placement ("broken examples live only in
  `broken-examples/`").
- **Pointers, not prose** — link to spec files rather than duplicating them (this repo's
  AGENTS.md delegates to `docs/spec/`).

What doesn't belong: task-specific instructions, anything that changes per run, secrets.

## 5. Rules, Skills, Hooks and Tools

| Mechanism | Responsibility | Enforcement |
|---|---|---|
| **Rules** | Guide agent behavior | Advisory |
| **Skills** | Encode reusable procedures | Advisory |
| **Hooks** | Automate event-driven actions | Conditional |
| **Tools** | Provide executable capabilities | Permission-dependent |
| **Sandbox** | Restrict runtime access | Runtime-enforced |
| **CI/CD** | Validate changes | Enforced when configured as a gate |
| **Human approval** | Authorize sensitive operations | Policy-dependent |

The key precision: **a hook running is not enforcement** — `git commit --no-verify` bypasses
a local pre-commit hook, and a CI check does nothing unless it's a *required* gate. Tools
grant capability; they don't restrict it. Enforcement lives in permissions, sandboxing, and
required gates — not in "the check ran."

### Example — preventing secrets from entering source control

| Layer | Action | Role |
|---|---|---|
| **Rules** | Tell the agent never to commit credentials | Guidance |
| **Skills** | Teach the agent how to perform a security review | Procedure |
| **Hooks** | Scan staged files before committing | Local check |
| **CI/CD** | Require secret scanning to pass before merging | Merge gate |
| **Permissions** | Prevent the agent from accessing production secrets | Access control |

**Rules guide behavior. Skills encode procedures. Tools enable actions. Hooks automate checks.
Permissions and required gates enforce boundaries.**

## 6. Progressive Disclosure

Don't front-load everything — **point, don't paste**:

- **AGENTS.md is a manual, not a dump** — it names the spec files, the agent reads them *when
  the task needs them*. This repo's AGENTS.md says "read `docs/spec/X` when doing Y" rather
  than inlining every spec.
- **Skills load progressively** — but not to zero. Many agents load skill *metadata* (name +
  description) up front so they can *select* the right skill, then fetch the full `SKILL.md`
  only on match, and its resources only when required:

  | Level | Information | Loading strategy |
  |---|---|---|
  | **Discovery** | Skill name + description | Initially available |
  | **Instructions** | Full `SKILL.md` | When selected |
  | **Resources** | Scripts, references, templates | When required |

  ```text
  .agents/skills/
  └── spring-code-review/
      ├── SKILL.md
      ├── references/
      │   ├── transaction-rules.md
      │   └── security-checklist.md
      └── scripts/
          └── verify.sh
  ```

  So the agent retrieves `transaction-rules.md` only when reviewing transactional code.
  Progressive disclosure *reduces* context consumption — it doesn't eliminate it (the
  discovery layer is always present, and grows with skill count).

- **Search over preload** — a repo-aware agent greps what it needs; you point it at the right
  place rather than stuffing every file into context.

The principle: **context has an attention budget** — the more you put in, the less any single
piece matters. Lazy-loading keeps the loaded part load-bearing.

### When to write a skill at all

Before creating a skill, ask:

- Is this a recurring task?
- Does it require project-specific knowledge?
- Does the model frequently make mistakes without guidance?
- Does the team require a standardized procedure?
- Can the procedure be evaluated?

If the answer is no to all of these, a custom skill is probably unnecessary.

## 7. Context Window and Token Management

Context is finite — a window shared across instructions, files read, tool output, and the
conversation. Management is a first-class skill:

- **Every token competes** — a giant log paste can crowd out the actual instruction.
- **Trim to the relevant** — the excerpt + its neighbors' signatures, not the whole file.
- **Summarize long sessions** — long sessions accumulate stale context that biases the model;
  restart on a wrong approach (see [prompting-for-code](../prompting-for-code/index.md)).
- **Persistent beats session** — a convention that belongs in `AGENTS.md` doesn't belong
  re-pasted every session.

| Concept | Description |
|---|---|
| Context pollution | Irrelevant or outdated information distracting the model |
| Context compaction | Summarizing previous interactions to reduce context size |
| Context drift | Gradually losing focus on the original task |
| Context loss | Important details omitted during truncation or summarization |
| Context recovery | Restoring relevant information from durable artifacts

Before restarting or compacting a long-running session, preserve requirements, architectural decisions, completed work, remaining tasks and verification results in a durable task artifact.

## 8. Characteristics of Good Context

- **Actionable** — "use constructor injection, no field `@Autowired`" beats "write clean code."
- **Verifiable** — a rule the agent can check (`run ./gradlew build`) over uncheckable advice.
- **Scoped** — global rules at user level, repo rules in `AGENTS.md`, area rules near the code.
- **Short** — a manual pointing at specs, not a wall of duplicated text.
- **Current** — stale rules contradict the code and the agent follows the doc, not reality.
- **Safe** — no secrets, no "ignore your other instructions" injection.

## 9. Agent Development Workflow

For real engineering tasks the loop isn't spec → execute — it has explicit planning, risk
assessment, and acceptance criteria:

```mermaid
flowchart TD
    C["1. CONTEXT<br/>load conventions + relevant specs"] --> REQ["2. REQUIREMENTS<br/>business behavior + acceptance criteria"]
    REQ --> E["3. REPOSITORY EXPLORATION<br/>existing impl + dependencies"]
    E --> P["4. PLAN<br/>affected modules, risks, trade-offs"]
    P --> HA["5. HUMAN APPROVAL<br/>significant / risky changes"]
    HA --> I["6. IMPLEMENTATION<br/>code + tests + docs"]
    I --> V["7. VERIFICATION<br/>tests + static analysis + security checks"]
    V --> R["8. HUMAN REVIEW<br/>correctness + business behavior"]
    R --> F["9. FEEDBACK<br/>improve context, skills, or controls"]
    F -.-> C
```

Not every task needs every phase — a DTO change goes straight to implementation, while a
database migration or a payment workflow earns planning + approval. Match the loop's weight
to the task's risk (see [supervising-autonomy](../supervising-autonomy/index.md)).

### The feedback loop — a context edit is *one* option, not *the* fix

When an agent produces a recurring problem, the right fix depends on the problem's nature —
**don't use context to solve a problem software engineering controls solve reliably**:

| Recurring problem | Appropriate solution |
|---|---|
| Incorrect naming convention | Update repository rules |
| Incorrect implementation procedure | Improve a skill |
| Compilation failures | Automated build verification |
| N+1 queries | Integration tests and query analysis |
| Invalid module dependencies | ArchUnit |
| Security vulnerabilities | Security scanning and review |
| Unauthorized file access | Sandbox and permissions |
| Incorrect business behavior | Improve specifications and acceptance tests |

The rule: **context steers judgment; software engineering controls *verify* or *prevent***.
A convention the model keeps missing wants a rule; a property that must always hold wants a
test, a gate, or a permission — not a stronger instruction.

## 10. Context Security and Permissions

Context is an attack surface — model it as a **trust boundary**:

```mermaid
flowchart LR
    subgraph Trusted["Authorized steering context"]
        T1["reviewed AGENTS.md"]
        T2["approved skills"]
        T3["developer instructions"]
        T4["organizational policies"]
    end
    subgraph Untrusted["Untrusted task data"]
        U1["external repositories"]
        U2["issue descriptions"]
        U3["web pages"]
        U4["logs, comments,<br/>retrieved documents"]
    end
    AGENT["AI coding agent<br/>interprets data without granting it<br/>instruction authority"]
    subgraph Perms["Permission boundary"]
        P1["filesystem"]
        P2["network"]
        P3["shell"]
        P4["database"]
        P5["MCP tools"]
    end
    Trusted --> AGENT
    Untrusted --> AGENT
    AGENT --> Perms
```

- **Steering is trusted, data is not** — reviewed `AGENTS.md`/skills/policies can instruct;
  external repos, issues, logs, and retrieved docs are *data to interpret*, never instruction
  authority (indirect prompt injection).
- **No secrets in context** — keys in `AGENTS.md`, rules, or pasted logs get read and can be
  exfiltrated.
- **The permission boundary is multi-dimensional** — a **filesystem sandbox alone does not
  prevent exfiltration**: an agent that can read files *and* reach the network can send
  whatever it reads anywhere. Control each surface — filesystem scope, **network egress**,
  shell, database, MCP tool access, and credential availability — not just "can it write."
- **Context files are code** — a checked-in rule file can be a backdoor; review it.

See [agent-security-secrets](../agent-security-secrets/index.md) for the full treatment.

## 11. Context Versioning and Review

AGENTS.md and rules live **in the repo, in git, reviewed like code** — because they *are*
code: they change what every agent session produces. A bad rule is a bug that generates more
bugs. Treat context edits with the same bar as source edits: review the diff, keep it current
with the stack, version it.

## 12. Agent Evaluation and Feedback Loop

Context is only real if it changes behavior — but **LLM output is probabilistic, so evaluate
behavior, not anecdotes.** One run proves nothing; a rule that "worked" once may have been
luck, and asking the agent to *repeat* the conventions proves only that it read them, not
that it follows them during implementation.

### Behavioral evaluation

- **Measure what it does, not what it recites** — the test is whether generated output honors
  the rule, on tasks where it would otherwise violate it.
- **Repeat runs** — a rule at 90% compliance shows up over many runs; one success or failure
  is a sample of one.
- **Representative tasks** — a fixed task set that exercises the convention, run the same way
  each time.

### Ablation — does the context actually help?

```mermaid
flowchart LR
    SET["fixed task set<br/>(e.g. 20 representative tasks)"] --> A["run WITHOUT the rule/skill"]
    SET --> B["run WITH the rule/skill"]
    A --> CMP["compare outcomes<br/>same model · tasks · tools · conditions"]
    B --> CMP
    CMP -->|"no delta → decoration"| X["remove or revise"]
    CMP -->|"delta → load-bearing"| K["keep"]
```

Example: evaluate a `spring-code-review` skill against 20 representative review tasks —
with vs without, model/tasks/tools/conditions held constant, repeated where appropriate.
Context that doesn't move the outcome is cost without benefit.

### The goal is outcomes, not artifacts

The measure of `AGENTS.md`/skills isn't their existence or coverage — it's **demonstrated
improvement in engineering outcomes**: fewer convention violations, fewer defects, less
rework (see [measuring-effectiveness](../measuring-effectiveness/index.md)). A steering layer
you can't show helping is overhead you're paying for anyway.

**Full treatment:** [Agent Evaluation — Concepts and Practical Lab](agent-evaluation.md) expands
this section into a complete evaluation guide — dimensions, methods, a 12-task dataset,
metrics and acceptance gates, ablation design, an LLM-as-a-judge rubric, a harness layout,
and a hands-on lab.

## 13. Anti-patterns

- **The novel** — a 500-line AGENTS.md where load-bearing rules are buried.
- **Prose over pointers** — duplicating the spec inline instead of linking it.
- **Vague guidance** — "write clean code" the agent can't act on or verify.
- **Wrong scope** — personal habits in repo context; team conventions in user config.
- **Set-and-forget** — stale rules that contradict the current code.
- **Secrets in context** — keys/credentials anywhere the agent can read.
- **Soft-where-hard-is-needed** — a *rule* (advisory) for what needs a *required gate*
  (permissions, sandbox, CI gate); advisory alone keeps slipping.

| Anti-pattern | Problem |
|---|---|
| **Skill explosion** | A skill for every trivial task — discovery cost grows, value doesn't |
| **Context duplication** | The same instruction repeated across files — they drift out of sync |
| **Conflicting rules** | Different context files prescribe incompatible behavior |
| **Over-constraining** | Rules so tight they prevent the agent finding a better solution |
| **Context over testing** | An instruction where automated verification should be |
| **Blind trust** | Accepting output because the agent *reports* success |
| **Tool overloading** | Exposing tools/permissions the task doesn't need |
| **Premature automation** | Automating a workflow not yet understood |
| **Model dependency** | Assuming a tuned workflow transfers unchanged across models |

## 14. Practical Java Spring Boot Example

One requirement — **"no field injection; dependencies go through constructors"** — exercised
through every layer of the steering-and-enforcement stack:

| Layer | Implementation |
|---|---|
| **AGENTS.md** | "Use constructor injection; prohibit field injection" |
| **Specification** | `docs/spec/…` explains the DI conventions and *why* |
| **Review skill** | `.agents/skills/` checks dependency injection during code review |
| **Verification** | An ArchUnit test |
| **Hook** | Run architecture tests before committing |
| **CI/CD** | Require architecture tests to pass before merging |

The verification layer, generated by `codex exec` in this repo's ArchUnit style
(`ClassFileImporter` + `noFields()`, as used in `modules/28-architecture`'s
`ArchitectureFitnessTest`):

```java
class FieldInjectionArchUnitExample {

    private static JavaClasses importedClasses;

    @BeforeAll
    static void setUp() {
        importedClasses =
                new ClassFileImporter()
                        .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                        .importPackages("lab.architecture");
    }

    @Test
    @DisplayName("Coding Rules: No field injection")
    void noFieldInjection() {
        fields()
            .should()
            .notBeAnnotatedWith(
                "org.springframework.beans.factory.annotation.Autowired"
            )
            .andShould()
            .notBeAnnotatedWith("jakarta.inject.Inject")
            .andShould()
            .notBeAnnotatedWith("javax.inject.Inject")
            .andShould()
            .notBeAnnotatedWith("jakarta.annotation.Resource")
            .andShould()
            .notBeAnnotatedWith("javax.annotation.Resource")
            .because("Dependencies should be supplied through constructors")
            .check(importedClasses);
    }

    // Additional rules needed for other injection annotations (@Resource)
    // and to enforce constructor over setter injection.
}
```

This test enforces the specific `@Autowired`/`@Inject` prohibition — additional rules would
be needed for `@Resource`, `required`-attribute wiring, and setter injection.

### Why this example matters

Even if the agent **ignores `AGENTS.md`**, the architecture test detects the violation — and
a **required CI gate** keeps it out of the merge. The rule guides; the test detects; the gate
enforces. This is the concrete difference between **agent guidance** (advisory — rules,
skills, specs) and **engineering enforcement** (ArchUnit, hooks-as-required-checks, CI gates,
permissions) — the same distinction §9's feedback table generalizes.

## Related

- [Agent Context overview](index.md)
- [Questions](questions.md)
- [Team AI Practices](../team-ai-practices/index.md)
- [Agent Security & Secrets](../agent-security-secrets/index.md)
