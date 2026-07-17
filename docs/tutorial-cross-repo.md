# Cross-Repo Dissonance and Intent Propagation

Linked-Intent Development (LID) is extremely powerful within a single repository, but modern microservice architectures rarely exist in isolation. In this tutorial, we will explore how LID and BMAD handle **Cross-Repo Dissonance**—when a requirement change in a downstream service is blocked by an upstream dependency.

## The Architecture
We have three microservices hooked together in a stream processing pipeline:
1. `dedupe`: Consumes raw events, deduplicates them, and emits to `cleaned`.
2. `dedup-consumer-1`: Consumes from `cleaned` and forwards 1:1 to `consumer-1-out`.
3. `dedup-consumer-1-1`: Consumes from `consumer-1-out` and processes the final event.

To ensure consistency across the enterprise, all three repositories share an identical `AGENTS.md` file that governs the LID workflow.

## The Shared Rule
Inside our global `AGENTS.md`, we have established the following mandatory rule for the BMAD Ideation phase:
> **Cross-Repo Intent Pipeline (MANDATORY)**
> If you detect an intent-gap or requirement change during Ideation (BMAD) that is blocked by an upstream dependency:
> - You must NOT silently work around it.
> - You must file an Issue in the upstream repository's issue tracker demanding the supporting change.
> - You must link that upstream issue in the downstream PRD/HLD as a blocker.

## The Scenario
The Product Manager for `dedup-consumer-1-1` updates their PRD to demand a new feature: **Token Enrichment**. The new requirement states that the service must extract a `user_id` field from the incoming payload and perform a database lookup.

### 1. BMAD Ideation Runs in `dedup-consumer-1-1`
Before any code is written, the BMAD agents run the Ideation Phase on the updated PRD. 
The Edge-Case Hunter agent traces the data lineage and realizes:
- *Wait, the upstream `dedup-consumer-1` service strips all metadata headers and only forwards the raw token string. The `user_id` field is dropped before it ever reaches `dedup-consumer-1-1`!*

### 2. Detecting the Upstream Blocker
Without LID and BMAD, an engineer might try to hack around this by writing a fragile regex to guess the user ID, or the feature would simply fail in production.

Instead, the BMAD agent references the `AGENTS.md` rule. It recognizes that fulfilling the new requirement is impossible without upstream support.

### 3. Propagating the Intent Gap
Following the mandatory rule, the BMAD agent takes the following actions:
1. **Lodges an Upstream Issue**: It automatically opens a GitHub Issue in the `dedup-consumer-1` repository: *"Feature Request: Forward `user_id` metadata in payload to support downstream Token Enrichment in `dedup-consumer-1-1`."*
2. **Blocks the Downstream Arrow**: In `dedup-consumer-1-1`'s HLD and EARS specs, the agent formally documents the blockage. It adds an explicit constraint: *"Blocked by upstream dependency: drobertsslowerai/dedup-consumer-1#42"*.

## Scenario 2: Deep Dependency Aggregation
The true power of LID across repositories is that it can aggregate High-Level Designs (HLDs) and Low-Level Designs (LLDs) from the entire dependency graph to trace a constraint back to its true source.

### The Situation
The Product Manager for `dedup-consumer-1-1` realizes that a 5-minute deduplication window is no longer sufficient. They update their PRD to demand: **"The service must operate on data that has been deduplicated over a 15-minute timeframe."**

### 1. BMAD Ideation Runs in `dedup-consumer-1-1`
The BMAD agent reads the new PRD. It then checks the local `README.md` and discovers its upstream dependency is `dedup-consumer-1`. 

### 2. Tracing the Graph
The agent fetches the HLD and LLD for `dedup-consumer-1` to see if it can fulfill the 15-minute deduplication requirement. 
- *Agent discovers:* `dedup-consumer-1` is just a 1:1 passthrough stream. It doesn't perform deduplication at all! However, it lists `dedupe` as *its* upstream dependency.

The agent follows the chain and fetches the HLD and LLD from the root `dedupe` repository.
- *Agent discovers:* The `dedupe` repository explicitly owns the deduplication logic, and its LLD enforces a strict **5-minute retention window**.

### 3. Precision Issue Lodging
Without LID, an engineer might mistakenly open a ticket on the immediate upstream service (`dedup-consumer-1`), leading to confusion, ticket-shuffling, and delays.

Because the LID agent has aggregated the intent from the entire graph, it knows exactly where the conflict originates. The agent skips `dedup-consumer-1` entirely and opens the formal GitHub Issue directly on the root repository, `dedupe`:

> *"Feature Request: Extend deduplication retention window from 5 minutes to 15 minutes to support downstream requirements in `dedup-consumer-1-1`."*

It then marks the downstream requirement in `dedup-consumer-1-1` as blocked by this exact issue in `dedupe`.

## Conclusion
By enforcing cross-repo rules in `AGENTS.md`, LID transforms localized requirement changes into an **automated, organization-wide dependency graph**. Downstream requirements safely propagate up the chain as highly accurate engineering tickets—targeted at the exact repository that owns the conflicting intent—ensuring alignment across the entire microservice ecosystem.
