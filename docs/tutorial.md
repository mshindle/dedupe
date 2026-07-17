# Linked-Intent Development (LID) Tutorial

## The Goal
The goal of Linked-Intent Development (LID) is to eliminate **intent-gaps**—the dangerous discrepancies that emerge when code behaves differently than the documented requirements, or when requirements change but the code is left behind.

In this tutorial, we will use our **Event Deduplication Service** to demonstrate how the LID methodology and its tools ensure your code and your requirements stay perfectly synchronized.

## The Architecture of Intent (The Arrow)
LID enforces a unidirectional flow of truth, known as "The Arrow":
`PRD → HLD → LLDs → EARS Specs → Tests → Code`

In our Dedupe service, this arrow looks like this:
1. **PRD** (`docs/prd.md`): Business requirement—"Strict duration of 5 minutes".
2. **HLD/LLD** (`docs/intent/dedupe/dedupe-lld.md`): Technical design—"Retention window of 5 minutes".
3. **EARS Spec** (`docs/intent/dedupe/dedupe-specs.md`): Formal contract—`[x] DEDUPE-003: Every 1 minute, the system shall expire and delete state store entries older than 5 minutes.`
4. **Code & Tests**: `DedupeProcessor.java` and `DedupeE2ETest.java` use explicit `@spec DEDUPE-003` annotations linking the logic directly back to the contract.

Let's look at how LID handles intent-gap scenarios using the `/update-lid` command.

---

## Scenario 1: Code Drift (Developer makes a rogue change)
### The Situation
A developer notices that some delayed duplicates are slipping through. Without consulting the product manager, they open `DedupeProcessor.java` and change the 5-minute expiration logic to **10 minutes**. They commit the code.

### The LID Two-Way Check
When a CI pipeline or the developer runs the LID verification tool (`/update-lid` check):
1. The tool reads the `@spec DEDUPE-003` annotation next to the modified code.
2. It cross-references the code's behavior with `DEDUPE-003` in `dedupe-specs.md`.
3. **Conflict Detected!** The code says 10 minutes, but the EARS spec and PRD enforce 5 minutes.

### The Resolution
LID immediately flags the intent gap. The system asks the developer:
> *"Your code implements a 10-minute window, but DEDUPE-003 requires 5 minutes. Did the intent diverge, or is this a bug?"*

If the 10-minute window is the new desired behavior, LID will force the developer to **walk the arrow** backwards: update the PRD, update the LLD, and update the EARS spec. This prevents undocumented "rogue" code from sneaking into production.

---

## Scenario 2: Requirement Drift (PM updates the spec)
### The Situation
The Product Manager officially decides that the deduplication window needs to be expanded. They update `docs/prd.md` to require a **15-minute** retention window. They merge the PRD change, but forget to tell the engineering team.

### The LID Two-Way Check
When the LID agent (`/linked-intent-dev` or `/update-lid`) evaluates the repository's state:
1. It compares the newly updated `prd.md` (15 minutes) against the downstream `dedupe-lld.md` and `dedupe-specs.md` (5 minutes).
2. **Conflict Detected!** The top-level intent no longer matches the technical specifications.

### The Resolution (Cascading Intent)
LID automatically cascades the new intent down the arrow:
1. It proposes an update to `dedupe-lld.md` to reflect the 15-minute window.
2. It changes `DEDUPE-003` in the EARS file from `[x]` (Implemented) to `[ ]` (Active Gap) and updates the text to say "15 minutes".
3. It creates a task for the developer: "Update `DedupeProcessor.java` and `DedupeE2ETest.java` to fulfill the new 15-minute requirement for `DEDUPE-003`."

---

## Scenario 3: Missing Traceability (The Un-Tested Spec)
### The Situation
While running the LID Two-Way Check in the previous section, the agent discovered a real intent-gap in this very repository!

### The LID Two-Way Check (How we found it)
The agent verified alignment straight down the arrow:
1. **PRD -> HLD -> LLD**: Verified that all documents demanded a 5-minute dedupe window and a 1-minute expiration punctuator.
2. **LLD -> EARS**: Verified that `DEDUPE-003` captured the 1-minute expiration rule.
3. **EARS -> Code**: Traced `@spec DEDUPE-003` to `DedupeProcessor.java:L42`, confirming the application implements the expiration logic.
4. **EARS -> Tests**: Scanned the `src/test/` directory for `@spec DEDUPE-003`. **No results were found.**

### The Resolution
Although the code was correctly written, the lack of a test meant the contract was not completely verified. The agent flagged this incomplete traceability map as an **Intent Gap**. The resolution is to write a test in `DedupeProcessorTest.java` that asserts the expiration logic and tag it with `@spec DEDUPE-003`. 

---

## Scenario 4: Ideation and Architectural Edge-Cases (Integrating BMAD)
### The Situation
LID itself does not ideate creatively—it is a strict traceability framework. However, when paired with a compatible creative agent-framework like **BMAD** (which supplies specialized agents like Product Managers, Architects, and Edge-Case Hunters), you guarantee holistic engineering quality.

For instance, the current deduplication service relies on a `FixedKeyProcessor` and an `envelope-store`. If Kafka uses **multiple partitions**, the application routes identical payloads to different nodes, which maintain isolated state stores. The deduplication breaks because one partition doesn't know what another partition has seen. 

### Supplying Creative Ideation Upfront
Because LID forces changes to originate at the top of the "Arrow of Intent," the right place to surface these edge-cases is during the creation or review of the **PRD** and **HLD**, before any code is written.

To ensure this happens automatically, we modify `AGENTS.md` to inject a BMAD ideation phase into the LID workflow. We would update the Linked-Intent Development rule in `AGENTS.md` from `HLD → LLDs...` to look like this:

```markdown
**Linked-Intent Development (MANDATORY)**
Consult the `linked-intent-dev` skill. All changes start with intent:
Ideation (BMAD) → PRD → HLD → LLDs → EARS → Tests → Code

- **Ideation Phase**: Before finalizing the PRD or HLD, you MUST invoke `bmad-agent-architect` and `bmad-review-edge-case-hunter` to brainstorm edge-cases (like multi-partition scaling, state persistence, or race conditions).
- Flag any discovered architectural constraints or ambiguities to the Product Owner for explicit resolution before proceeding down the arrow.
```

### The Result
By modifying `AGENTS.md` to inject BMAD's creative ideation at the top of the arrow, the agent will analyze the deduplication request and ask the Product Owner:
> *"I notice the PRD demands 100% duplicate filtering, but the proposed Kafka Streams app will break on multi-partition topics unless we introduce a global state store or re-key the stream. Should we ask the Product Owner if multi-partition streams are expected, or constrain the PRD to single-partition topics?"*

This prevents engineers from writing the wrong code in the first place and explicitly documents the constraint (e.g., *"The service will operate on a single-partition topic"*) in the PRD, which LID then guarantees is respected all the way down to the code.

---

## Conclusion
By explicitly chaining business intent (PRD) all the way down to a single line of Java (`@spec`), LID ensures that:
- **Code cannot silently deviate from the requirements.** (Tests and LID checks will fail).
- **Requirements cannot silently change without breaking the build.** (LID cascades the change, un-checks the EARS box, and creates explicit work tickets).
- **Edge cases are resolved upstream.** (Architectural conflicts are caught before they reach the code).

This two-way check guarantees your documentation, tests, and source code remain a single, unified source of truth.
