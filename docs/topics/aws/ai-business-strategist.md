# AWS AI Business Strategist (AIB-C01)

This exam focuses on selecting, governing, and scaling AI initiatives that deliver measurable
business outcomes. For current scheduling and exam details, use the certification page and
exam guide. [AWS certification](https://aws.amazon.com/certification/certified-ai-business-strategist/) ·
[AWS exam guide](https://docs.aws.amazon.com/aws-certification/latest/ai-business-strategist-01/ai-business-strategist-01.html)

| Scored domain | Weight | Decision to practice |
|---|---:|---|
| AI literacy | 24% | Match the business problem to the right solution type. |
| AI strategy and value creation | 28% | Prioritize opportunities and measure incremental business value. |
| Governance and responsible leadership | 24% | Assign accountability and manage risk over the lifecycle. |
| Readiness, leadership, and transformation | 24% | Build capabilities and move from pilots to sustainable operations. |

## 1. Define the process before selecting technology

Map the people, inputs, decisions, and exception paths. Ask whether deterministic
automation, predictive ML, generative assistance, or a tool-using agent fits the task.
Compare the cost of mistakes and the reversibility of actions. For example, draft
support replies with a human reviewer before allowing autonomous customer-facing actions.

Use a buy, customize, or build decision. Compare time to value, data constraints,
integration effort, control, vendor dependence, and operating cost. A solution that
wins a demo can fail when it needs to connect to operational data and teams.

## 2. Turn value into a measurable hypothesis

Start with a baseline, target, owner, and measurement window. Separate leading indicators
such as adoption and usage from outcome metrics such as resolution time or verified
customer satisfaction. Include guardrail metrics such as error rate and incident severity.
Use a pilot comparison group or phased rollout when practical.

**Worked case.** A support team handles 10,000 eligible tickets per month. In the pilot,
a draft assistant saves two minutes on 60% of tickets, or 200 staff hours per month.
At a loaded rate of $30 per hour, the estimated capacity value is $6,000 per month.
If recurring cost is $4,000, the estimated monthly operating benefit is $2,000 before
one-time investment. Count savings only to the extent the organization can actually
redeploy the time or avoid cost. Include inference, data integration, review,
monitoring, training, and change-management costs in the full business case.

Rank opportunities by value, feasibility, risk, and strategic fit. Scale the strongest
cases after validating assumptions. Competitive advantage may come from proprietary
workflows, data quality, or faster execution as much as from model choice.

## 3. Put governance into decision rights

| Decision | Accountable owner or group | Evidence |
|---|---|---|
| Approve the use case and goals | Business sponsor and risk owner | Use-case inventory, impact assessment, success and stop criteria |
| Approve data and vendor access | Data owner, security, privacy, and relevant legal stakeholders | Data inventory, permitted uses, vendor due diligence, access and retention controls |
| Approve production release | Product owner and designated risk reviewers | Evaluation across groups, human oversight, escalation path, rollback plan |
| Manage changes and incidents | Service owner with governance oversight | Monitoring, incident records, model or prompt versions, periodic reassessment |

Recognize frameworks such as NIST AI RMF and ISO/IEC 42001 as ways to structure
risk management and governance. Confirm applicable obligations with the relevant
organization and jurisdiction. Design proportional controls for higher-impact decisions.
A guardrail or vendor report can supply evidence within a larger control process.

## 4. Move from pilot to adoption

Assess readiness across strategy, leadership, people, data, technology, and governance.
Check data ownership, quality, access, and lineage. Assign a process owner and train
staff on review, escalation, and when to override an answer. Use a cross-functional
team to establish shared evaluation, security, and procurement practices that
individual product teams can reuse.

For the support assistant, pilot with one queue. Expand to more queues only after
the pilot meets the agreed value and safety thresholds. Use phased rollout, support
champions, feedback loops, and incident ownership. Revisit the baseline when the
workflow changes. Stop or redesign if defect costs or low adoption erase the benefit.

??? question "Adoption is high, but resolution time and satisfaction are unchanged. What do you do?"
    Check where users spend time after the draft and whether reviews or handoffs shifted
    the work. Segment by ticket type and compare outcomes with the baseline. Refine or
    stop the pilot based on its business and safety metrics.

## Make a funding and rollout decision

### Compare value, risk, and organizational readiness

Give each initiative an owner and a baseline. Compare expected value, time to benefit,
integration and evaluation effort, data quality, and risk exposure. Keep hard constraints
such as an unresolved data-use restriction outside a weighted score, so a high expected
benefit cannot hide a release blocker.

| Portfolio choice | What to measure | What to decide |
|---|---|---|
| Ready, low-risk workflow | Baseline cost or latency, adoption, exception rate | Run a bounded pilot with a named process owner. |
| High-value workflow with fragmented data | Missing coverage, data ownership, integration and quality cost | Fund the data work and re-estimate the case before the pilot. |
| High-impact decisions about people | Potential harms, representativeness, human override, auditability | Define oversight and review milestones with risk owners. |
| Strong pilot metrics in one team | Results by cohort, support load, total operating cost | Expand in phases with a rollback and escalation plan. |

**Worked sensitivity analysis.** The support draft example estimates $6,000/month of gross
capacity value at 60% usage. That assumes the two-minute gain is net of review time and all
saved capacity can be redeployed. At 40% usage, the same estimate falls to $4,000, covering
only the recurring cost. If only half the saved time can be redeployed at that usage,
realizable value is $2,000 and monthly operating benefit is **−$2,000**. Document the plausible
range before committing to an enterprise rollout. For one-time costs and longer horizons,
use a payback or discounted cash-flow measure as appropriate.

An AI Center of Excellence can own shared procurement, evaluation, and risk standards.
Keep business ownership and support close to the adopting teams. Decide which controls are
centralized and which decisions can be made locally. Track adoption by cohort and workflow,
and use feedback to find training, accessibility, and process barriers.
[AWS strategy and value domain](https://docs.aws.amazon.com/aws-certification/latest/ai-business-strategist-01/ai-business-strategist-01-domain2.html) ·
[AWS readiness and transformation domain](https://docs.aws.amazon.com/aws-certification/latest/ai-business-strategist-01/ai-business-strategist-01-domain4.html)

## Exam-style cases

??? question "1. AI literacy — pick the least complex viable solution"
    Invoices are rejected when an exact tax code and amount threshold match published rules.
    Exceptions go to a reviewer. What should the sponsor pilot first?

    A. A free-form LLM deciding every invoice. B. Deterministic rules with an exception workflow.
    C. A reinforcement learning policy. D. An agent allowed to rewrite the policy.

    **B.** A stable, explainable rule set fits the requirement and is easier to verify.
    AI could help with unstructured extraction if that becomes a separate bottleneck.

??? question "2. Value creation — adoption looks good but benefits are unproven"
    Eighty percent of staff use a draft tool. The sponsor says usage proves ROI. Which action
    gives the strongest evidence?

    A. Count prompts per user. B. Extend access to every queue.
    C. Compare eligible workflows against a baseline and measure net time, quality, and cost.
    D. Choose a larger model.

    **C.** Usage is a leading indicator. Compare outcomes and include review effort, costly
    errors, and recurring costs. Higher adoption can coexist with flat value.

??? question "3. Governance — a new vendor wants production data"
    A useful vendor pilot requests sensitive records for ongoing improvement. What should
    the sponsor do before enabling it?

    A. Grant access because the pilot succeeded. B. Let the model redact records after export.
    C. Confirm purpose, data rights and retention, assess the vendor, and approve proportional controls.
    D. Proceed after measuring latency.

    **C.** Data-use authority and risk controls need a decision before production access.
    Pilot performance and latency do not address the new data use.

??? question "4. Transformation — two business units want the same pilot"
    One unit has strong data ownership and trained reviewers. The other has unclassified
    source data and no support owner. What is the best next step?

    A. Launch across both on the same day. B. Keep the AI team solely accountable for both units.
    C. Expand first where readiness and controls meet the thresholds, and close the other gaps.
    D. Cancel both because readiness differs.

    **C.** Staged deployment tests adoption and operational support under controlled conditions.
    Establish data ownership and accountability before expanding to the second unit.


??? question "5. Investment — choose whether to fund a full rollout"
    A three-month pilot estimates $2,000 monthly operating benefit before a $30,000
    one-time rollout cost. Leadership requires payback inside 12 months. Can the pilot
    justify the rollout under those assumptions?

    **No.** Simple payback is 15 months at the estimated benefit. The business case needs
    lower costs, at least $2,500 monthly benefit for a 12-month payback, or a decision to
    change the hurdle. Recheck benefit realization and ramp-up before substituting a more
    optimistic estimate. Other strategic benefits can be documented separately.

### Decision memo exercise

Write a one-page approval memo for the draft assistant. Include a baseline and comparison
group, a range for value and costs, the risk owner, release and stop criteria, operating
ownership, and the next expansion decision. If any of those are unknown, specify the
evidence the pilot must produce.

## Related

- [AI and ML foundations](ai-practitioner.md)
- [Generative AI application implementation](generative-ai-developer.md)
