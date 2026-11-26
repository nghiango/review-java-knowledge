---
name: distributing-practice-questions
description: Use when a scratch file of practice or interview Q&As must be sorted into topic practice pages, de-duplicated into one primary question, or rewritten into memorable answers
argument-hint: "[scratch-file]"
---

# Distributing Practice Questions

A scratch file (e.g. `docs/temporary-practise.md`) collects raw practice Q&As. This skill turns it
into a `## Practice Q&A` section inside each topic's `docs/topics/<slug>/questions.md` —
de-duplicated and rewritten so the answers are easy to recall.

**REQUIRED READING:** `docs/spec/curriculum.md` (slug registry) and
`docs/spec/documentation-conventions.md`. The canonical bank lives in the level sections of the same page — the `## Practice Q&A`
section is the lightweight recall counterpart (see Rules).

## Output shape

Append to the `## Practice Q&A` section of `docs/topics/<slug>/questions.md` (create the
section before `## Related`, or at the end if there is none):

````markdown
## Practice Q&A

Quick-recall questions. Answers are collapsed; think before revealing. The canonical
versions of these questions, with runnable example classes, live in the sections above.

### <Primary question>

```java
<the source question's code block, if it had one>
```

Merged from: Q1 + Q2
Canonical: [Q4 — <title>](../<slug>/questions.md#<heading-anchor>)
Also relevant: [Core Java](../core-java/index.md)

??? question "Reveal answer"
    <easy-to-remember answer>

### <Next question> ...
````

- `<slug>` is taken **verbatim** from the curriculum slug registry; the folder must already exist.
- Headings are stable titles — **no numbering** (`### <question>`). Numbers in headings break
  anchors whenever questions are added or reordered.
- **Keep the question's code block.** Carry the source snippet's code over unchanged, and give the
  fence a language tag (`java`, `text`, `sql`, …) if it has none. The question's remaining prose goes
  in the heading; the code block sits directly under it. A concrete snippet is what makes the
  question understandable at a glance — only the **prose** has to stay short.
- `Merged from:`, `Canonical:` and `Also relevant:` go **directly under the `###` heading** (after
  the code block), above the admonition — they are provenance, not answer text, so they stay visible
  while the answer is collapsed. Emit each line only when it applies. `Merged from:` lists scratch
  variants only — updating an existing practice question in place does not add it.
- `Canonical:` links the same-intent canonical question **in the same page** (`#<heading-anchor>`)
  when one exists; omit it otherwise.
- `Also relevant:` links the sibling topic's **`index.md`** when the question also belongs to a
  second topic — never a concept page, never a second copy of the question.
- No separate nav entry — the section ships inside `Interview Questions`. Link it from
  `docs/topics/<slug>/index.md` as `(questions.md#practice-qa)` where useful.

## Steps

1. **Read the whole scratch file.** Number every Q&A before classifying anything.
2. **Classify** each Q&A to exactly one slug from the registry. Put secondary topics on an
   `Also relevant:` line — never a second copy.
3. **De-duplicate.** Same intent → one **Primary Question**. Prefer the clearest source wording;
   if no single variant covers every one, write a new short question that does. Keep the most
   complete code block of the variants — shortening applies to the prose, never to the code. Record
   the variants under it as `Merged from: Q1 + Q2`.
4. **Check the repo for collisions.** *Same intent* means the same concept **and** the same expected
   answer — a related-but-different question stays separate. An existing `## Practice Q&A` question
   with the same intent is updated in place, never duplicated. A match in the canonical sections is
   **not** a reason to skip the practice question, and **never** a reason to edit the canonical
   sections — add a `Canonical:` link instead (see Rules).
5. **Rewrite each answer** using the Answer contract below.
6. **Append or update** the `## Practice Q&A` section of `docs/topics/<slug>/questions.md` for every
   topic that received a question.
7. **Wire it up:** link the section from the topic `index.md` (`questions.md#practice-qa`).
8. **Report** the distribution table (below). Leave the scratch file in place unless asked to clear it.

## Answer contract (easy-to-remember)

Every answer is a **bold one-line verdict**, then **3–6 short bullets**, then a **one-line takeaway**.
Use plain indented bullets inside the admonition — the repo's existing question style — not blockquotes.
This deliberately differs from the canonical `questions.md` reveal contract (which prefixes
`**Short Answer:**`): practice pages are recall aids, not the canonical bank.

- **Plain words.** Say "the object is a different instance", not "reference inequality holds".
- **Short sentences.** One idea each; aim under ~15 words.
- **Bold the key terms and the results** (`false`, `visibility`, `atomicity`, `at-least-once`).
- **Bullets for anything list-shaped**: causes, fixes, steps, trade-offs.
- **Always say the fix.** Every "why is this broken" answer ends with what to do instead.
- Keep it accurate: never drop a caveat just to make it shorter.

```markdown
??? question "Reveal answer"
    - **<One-line verdict.>**
    - <What happens.>
    - <Why it happens.>
    - <Consequence in practice.>
    - **Fix:** <what to do instead.>
    - **Takeaway:** <one memorable line.>
```

## Rules

| Rule | Why |
|---|---|
| Practice Q&A lives in `questions.md`, never a separate page | One canonical bank per topic: level sections with `--8<--` example classes above, the `## Practice Q&A` recall section at the bottom. |
| A canonical-section match is linked, not merged | The canonical sections keep their own levels and example classes; the practice section stays a recall aid. |
| The practice section answers; it does not re-explain | `concepts.md` is the canonical explanation — link it, never repeat it. |
| One primary slug per question | A question stored under two topics drifts; questions are found by topic. |
| Slug from the registry, verbatim | Never invent a topic folder — route an off-topic question to the nearest existing slug. |
| Merged questions keep the clearest wording | The Primary Question is what gets recalled, so its **prose** must be short. |
| Keep the source question's code block | The snippet is what makes the question understandable at a glance; it is not part of the prose you shorten. |
| A snippet that is a repo file uses `--8<--`; a hand-written illustration stays inline | If the code exists as a file under `modules/` or `tracks/`, include it so it cannot drift; a short `em.find(...)` sketch that is not a file is teaching text. |
| The scratch file is not published content | Never add it to nav or link it from topic pages — it is raw input. |
| Re-running is idempotent | The scratch file grows over time — distribute only what is new, update what changed. |

## Distribution report

End with a table so the user can see where everything landed:

| Topic (slug) | Questions | Merged from |
|---|---|---|
| jpa-hibernate | 1 | Q1 + Q2 |
| concurrency | 1 | Q3 + Q4 |

Plus one summary line: `N scratch Q&As → M unique questions across K topics`.

## Common mistakes

- Putting practice Q&A in a separate `practice.md` page — it belongs in `questions.md`.
- Adding numbers back into headings (`### Q3. ...`) — they rot the moment questions are reordered.
- Editing the canonical sections to "avoid duplication" — link the canonical question instead.
- Answering "what is X" but never "so what breaks / what do I do instead".
- Merging duplicates by keeping the *longest* question instead of the clearest.
- Stripping the code block out of a question while shortening its prose — the example is what makes
  the question concrete.
- Duplicating an existing Practice Q&A question instead of updating it in place.
- Treating the scratch file as a real page — adding it to nav or linking it.
- Inventing a slug folder for an off-topic question instead of routing it to the nearest topic.
